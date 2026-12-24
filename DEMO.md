# Demo guide

About 7 minutes. It uses its own database, `conphinity_demo`, so your normal data is not touched.

## Set up (once)

Use the settings from the [README](README.md), with the same `DB_APP_PASSWORD` as your normal setup. The bootstrap
script resets that password for every database on the server.

1. `PGDATABASE=conphinity_demo bash scripts/bootstrap-db.sh`
2. `export DB_URL=jdbc:postgresql://localhost:5432/conphinity_demo`, then `mvn spring-boot:run`. Leave it running.
3. In a second terminal: `bash scripts/seed-demo.sh`. It asks you to choose one password for all the demo logins.
4. In a third: `cd frontend && npm start -- --proxy-config proxy.demo.conf.mjs`

| Login | Accounts |
|---|---|
| `asha@demo.test` | `100000000001` savings, `100000000002` current |
| `rohan@demo.test` | `100000000003` savings |
| `meera@demo.test` | `100000000004` savings |
| `kabir@demo.test` | `100000000005` current (frozen), `100000000006` savings (closed) |
| `admin@demo.test` | none |

## Just before you present

- Open http://localhost:4200 in two Chrome windows, side by side: **Asha** in one, **admin** in the other.
- Log in last. Sessions end after 15 minutes, and reloading the page logs you out.

## Run order

**1. Transfer (1 min).** As Asha: Transactions > Transfer, from `100000000001` to `100000000003`, amount `1500`.
*Say:* both accounts change in one database transaction, or neither does.

**2. No overdraft (30 s).** Enter the amount `9999999`. The form refuses it.
*Say:* the server checks again under a row lock, and the database itself rejects a negative balance.

**3. Statement (1 min).** Dashboard > Statement on the savings account. Filter to one past month.
*Say:* the running balance is worked out from the whole ledger, so it stays correct when filtered.

**4. Lost reply (2 min).** The one to slow down for.
   1. Transactions > Transfer, `100000000001` to `100000000003`, amount `1000`, narration exactly `Lose reply`. The demo
      proxy lets the server take the money, then replaces the reply with a timeout.
   2. Press **Transfer**. Asha sees "We could not confirm this payment".
   3. In the admin window, set Status to Active and back to All, which reloads the accounts. Asha's balance is already
      1,000 lower.
   4. As Asha, press **Try again**. It says the transfer is recorded.
   5. Open the statement: the 1,000 appears once.

*Say:* the retry carries the same key, so the server returned the first result instead of paying again.

**5. Freeze (1 min).** As admin: Accounts > Freeze on `100000000001`. As Asha: try to transfer `10`. It is refused.
Unfreeze the account before you go on.

**6. Interest (1 min).** As admin: Reports > Run interest job for last month. It credits 3 accounts. Run it again: 0
credited, 3 skipped.
*Say:* one key per account per month makes a repeat harmless.

**7. Reports (30 s).** On the same page: interest by month, and top accounts by volume.

## If something goes wrong

- **Step 4 shows success straight away:** the narration was not exactly `Lose reply`, or the frontend was started without
  the demo proxy.
- **Logged out:** log in again. An unconfirmed payment is still there afterwards.
- **"No accounts credited" in step 6:** interest for last month was already run. Reset, or use it to make the point.

## Reset

Stop the app, run `dropdb -U postgres conphinity_demo`, and repeat the set-up. This deletes only the demo database.
