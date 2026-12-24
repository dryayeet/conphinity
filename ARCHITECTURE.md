# Architecture note

Conphinity is a small core-banking system. Customers hold accounts, move money and read statements. Admins freeze and
close accounts, run monthly interest and read reports. This note explains how it is built and why.

The main rule: **every balance change commits together with a ledger row that explains it, and ledger rows are never
changed.**

## System

```mermaid
flowchart LR
    B[Browser<br/>Angular 19 app] -->|HTTPS| N[Nginx<br/>TLS 1.3, static files,<br/>rate limits, admin IP range]
    N -->|/api/v1| A1[Spring Boot node]
    N -->|/api/v1| A2[Spring Boot node]
    A1 --> P[(PostgreSQL 16)]
    A2 --> P
```

- **Frontend:** formats data and catches input mistakes early. It enforces nothing: the server repeats every check.
- **Backend:** controllers validate input, services hold the rules, repositories reach the database. No session state is
  kept in memory, so any node can answer any request.
- **Database:** the only shared state. It holds the ledger, row locks, revoked tokens and the scheduler lock, so there is
  no Redis or message queue to run.
- **Nginx:** the deployment design in `deploy/nginx/`. Local development does not need it.

## Data model

| Table | Holds | App role may |
|---|---|---|
| `users`, `customers` | Login and lockout state, personal details | read, insert, update |
| `accounts` | Type, status, current balance, interest rate | read, insert, update |
| `transactions` | The ledger | read, insert |
| `audit_logs` | Logins, logouts, registrations, account status changes, interest runs | read, insert |
| `idempotency_records` | Replies to account-opening requests | read, insert |
| `revoked_tokens` | Logged-out tokens until they expire | read, insert, delete |
| `shedlock` | Which node is running the interest job | read, insert, update |

The app connects as `conphinity_app`, which has no permission to update or delete ledger or audit rows, so a bug in the
app cannot rewrite history. Migrations run under a separate role.

`accounts.balance` repeats what the ledger adds up to. It is kept so that a balance check does not have to sum the whole
ledger. Both are written in one database transaction, and a `CHECK` constraint rejects a negative balance.

Money is `NUMERIC(19,4)` in the database, `BigDecimal` in Java and a string in JSON. It is never a floating-point number.

## How a transfer works

```mermaid
sequenceDiagram
    participant U as Browser
    participant S as TransactionService
    participant D as PostgreSQL
    U->>U: Save payment and its key
    U->>S: POST /transfers with Idempotency-Key
    S->>D: Lock both accounts, lower ID first
    S->>S: Check the caller owns the source
    S->>D: Look up the key
    alt Key already used
        S-->>U: Original result
    else New key
        S->>S: Check both are active and funds are enough
        S->>D: Update balances, insert OUT and IN rows
        D-->>S: Commit
        S-->>U: Result
    end
    U->>U: Forget the key
```

- **Concurrent payments:** row locks make payments on one account wait their turn, so two withdrawals cannot spend the
  same money. Locking the lower ID first means two opposite transfers cannot deadlock.
- **Retries:** the ledger's key column is unique, and keys are scoped to the user. A repeated key returns the first
  result. The same key with a different account, type or amount is refused with 409.
- **Lost replies:** the browser saves the payment before sending it and keeps the key until the server gives a definite
  answer. Until then it offers a retry of that payment instead of a new form. This survives leaving the page, a reload
  and a new login.
- **Two rows per transfer:** one debit and one credit, linked by `reference_id`.

Deposits and withdrawals follow the same path with one account.

## Statements and reports

These use SQL directly. The running balance is a window function over the account's whole ledger, and the date filter is
applied afterwards, so a filtered statement still shows true balances. Rows are ordered by `transaction_id`, because
the row lock makes that the real order for an account, while clocks can differ between nodes.

The interest report and the top accounts report are aggregate queries, open to admins only.

## Monthly interest

The job runs at 00:05 IST on the 1st and pays active savings accounts for the month that just ended:

`interest = month-end balance x annual rate / 12`, rounded half-even to 4 places.

- The balance comes from the ledger as it stood at month end, so a late run pays the same as one on time.
- Each account commits separately. One failure is counted and logged, and does not undo the others.
- The key `INT_YYYY_MM_ACC_<id>` allows one credit per account per month, so running the job again is safe. ShedLock
  also stops two nodes from starting the scheduled job together.

## Security

- **Login:** passwords are hashed with BCrypt. Five wrong passwords in a row lock the login for 15 minutes. A wrong
  password, an unknown email and a locked login all return the same 401.
- **Tokens:** signed JWTs that last 15 minutes, held in browser memory only. Each request reloads the user from the
  database, so a deactivated user or a changed role takes effect at once. Logout revokes the token.
- **Access:** admin and report URLs need the `ADMIN` role. Customers can reach only their own accounts, checked on the
  server for every request.
- **Tracing:** every request has a correlation ID that appears in the logs.

## Decisions and trade-offs

| Decision | Why | Cost |
|---|---|---|
| Lock rows instead of retrying on conflict | Payments give a clear yes or no | Payments on one busy account queue up |
| Store the balance as well as the ledger | Fast balance checks | Two values that must be written together |
| Keep revoked tokens in PostgreSQL | One less system to run | Database reads on every request |
| Keep the token in memory only | Not left in browser storage | A reload logs the user out |
| Interest on the month-end balance | Simple and repeatable | Ignores how the balance moved during the month |

## Known limits

- A payment waiting for confirmation is remembered per browser tab. Closing the tab forgets it, so the customer should
  check the statement before paying again.
- Account opening does not have that protection yet. A lost reply could lead to a second, empty account.
- Rate limits are per IP address in Nginx, not per user.
- Accounts always open with a zero balance.
- The ledger allows a `REVERSAL` type, but there is no reversal feature.
- The Nginx configuration has not been run on a live server.

## Tests

Unit tests cover the money rules. Integration tests run on a real PostgreSQL through Testcontainers and cover concurrent
payments, repeated keys, lockout, interest and access between customers. Frontend tests cover payment retries, session
expiry and money formatting. See the [README](README.md) for how to run them.
