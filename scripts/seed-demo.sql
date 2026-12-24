-- Demo data: one admin, four customers, six accounts, and three full past months of history.
-- Run through scripts/seed-demo.sh, as a superuser: the app role cannot backdate or reset a ledger.
-- Everything is one transaction, so a failed check leaves the database empty.
\set ON_ERROR_STOP on
\getenv demo_password DEMO_PASSWORD
BEGIN;
SET LOCAL TIME ZONE 'Asia/Kolkata';
SET LOCAL client_min_messages = warning;

DO $$
BEGIN
    IF current_database() <> 'conphinity_demo' THEN
        RAISE EXCEPTION 'Refusing to seed "%". Demo data goes only into conphinity_demo.', current_database();
    END IF;
    IF EXISTS (SELECT 1 FROM users) THEN
        RAISE EXCEPTION 'conphinity_demo already has users. To start again, see "Reset" in DEMO.md.';
    END IF;
END $$;

CREATE EXTENSION IF NOT EXISTS pgcrypto;

CREATE TEMP TABLE person (email TEXT, full_name TEXT, pan TEXT) ON COMMIT DROP;
INSERT INTO person VALUES
    ('admin@demo.test', NULL,          NULL),
    ('asha@demo.test',  'Asha Rao',    'ASHAR1001A'),
    ('rohan@demo.test', 'Rohan Verma', 'ROHAN1002B'),
    ('meera@demo.test', 'Meera Iyer',  'MEERA1003C'),
    ('kabir@demo.test', 'Kabir Shah',  'KABIR1004D');

INSERT INTO users (email, password_hash, role, created_at)
SELECT email, crypt(:'demo_password', gen_salt('bf', 10)),
       CASE WHEN full_name IS NULL THEN 'ADMIN' ELSE 'CUSTOMER' END,
       date_trunc('month', now()) - INTERVAL '3 months'
FROM person;

INSERT INTO customers (user_id, full_name, email, pan_number, created_at)
SELECT u.user_id, p.full_name, p.email, p.pan, u.created_at
FROM person p JOIN users u USING (email)
WHERE p.full_name IS NOT NULL
ORDER BY u.user_id;

INSERT INTO accounts (account_number, customer_id, account_type, interest_rate, created_at)
SELECT a.number, c.customer_id, a.type, a.rate, c.created_at
FROM (VALUES
    ('100000000001', 'asha@demo.test',  'SAVINGS', 4.00),
    ('100000000002', 'asha@demo.test',  'CURRENT', 0.00),
    ('100000000003', 'rohan@demo.test', 'SAVINGS', 4.00),
    ('100000000004', 'meera@demo.test', 'SAVINGS', 4.00),
    ('100000000005', 'kabir@demo.test', 'CURRENT', 0.00),   -- frozen below
    ('100000000006', 'kabir@demo.test', 'SAVINGS', 4.00)    -- emptied, then closed below
) AS a(number, email, type, rate)
JOIN customers c USING (email)
ORDER BY a.number;

-- What happened, in short account numbers. src pays, dst receives. m counts months since the start.
CREATE TEMP TABLE event (at TIMESTAMPTZ, src INT, dst INT, amount NUMERIC(19, 4), narration TEXT) ON COMMIT DROP;
INSERT INTO event
SELECT date_trunc('month', now()) - INTERVAL '3 months' + make_interval(months => m, days => day - 1, hours => hour),
       src, dst, amount, narration
FROM (VALUES
    (0,  1, 10, NULL, 1, 40000.00, 'Opening deposit'),
    (0,  1, 11, NULL, 3, 25000.00, 'Opening deposit'),
    (0,  1, 12, NULL, 4, 60000.00, 'Opening deposit'),
    (0,  2, 10, NULL, 5, 30000.00, 'Opening deposit'),
    (0,  2, 11, NULL, 6,  5000.00, 'Opening deposit'),
    (0, 20, 15, 6, NULL,  5000.00, 'Moving to another bank'),
    (0,  9, 13, 4, 3,     1800.00, 'Dinner split'),
    (1, 14, 18, 3, 4,     3200.00, 'Concert tickets'),
    (1, 17, 12, 5, NULL, 12000.00, 'Stock purchase'),
    (2, 11, 16, NULL, 5, 18500.00, 'Client payment'),
    (2, 19, 20, 4, 1,     2400.00, 'Weekend trip share'),
    (2, 24, 10, 2, NULL,  4999.00, 'Headphones')
) AS once(m, day, hour, src, dst, amount, narration)
UNION ALL
SELECT date_trunc('month', now()) - INTERVAL '3 months' + make_interval(months => m, days => day - 1, hours => hour),
       src, dst, amount + step * m, narration
FROM generate_series(0, 2) AS m, (VALUES
    ( 3,  9, NULL, 1, 85000.00,   0.00, 'Salary'),
    ( 3, 10, NULL, 4, 62000.00,   0.00, 'Salary'),
    ( 5, 11, 1, 3,    22000.00,   0.00, 'Rent'),
    ( 6, 19, 1, NULL,  6450.00, 385.50, 'Groceries'),
    ( 7,  9, 1, 2,    15000.00,   0.00, 'Monthly budget'),
    (12, 20, 2, NULL,  2310.00, 145.75, 'Electricity bill'),
    (15, 18, 3, NULL,  8000.00, 500.00, 'Cash withdrawal'),
    (21, 13, 2, NULL,   999.00,   0.00, 'Broadband'),
    (25, 17, 4, NULL, 18750.00, 900.00, 'Car loan')
) AS monthly(day, hour, src, dst, amount, step, narration);

-- Posts one ledger row and moves the balance with it, as the app does. The CHECK constraint on
-- accounts.balance stops the seed if an account would ever go below zero.
CREATE FUNCTION pg_temp.post(ref UUID, key TEXT, acct INT, other INT, kind TEXT, side TEXT,
                             amt NUMERIC, note TEXT, ts TIMESTAMPTZ) RETURNS VOID LANGUAGE sql AS $$
    INSERT INTO transactions (reference_id, idempotency_key, account_id, counterparty_account_id,
                              transaction_type, direction, amount, narration, created_at)
    SELECT ref, key, a.account_id, o.account_id, kind, side, amt, note, ts
    FROM accounts a LEFT JOIN accounts o ON o.account_number = (100000000000 + other)::TEXT
    WHERE a.account_number = (100000000000 + acct)::TEXT;
    UPDATE accounts SET balance = balance + CASE side WHEN 'CREDIT' THEN amt ELSE -amt END
    WHERE account_number = (100000000000 + acct)::TEXT;
$$;

-- Events are posted in date order, because statements are ordered by transaction_id.
DO $$
DECLARE
    first_month TIMESTAMPTZ := date_trunc('month', now()) - INTERVAL '3 months';
    month_start TIMESTAMPTZ;
    e RECORD;
    n INT := 0;
    ref UUID;
BEGIN
    FOR m IN 0..2 LOOP
        month_start := first_month + make_interval(months => m);

        -- Interest for the month before, at the time the real job runs. Last month is left unpaid for the demo.
        IF m > 0 THEN
            FOR e IN SELECT account_id, right(account_number, 1)::INT AS acct,
                            round(balance * interest_rate / 1200, 4) AS interest
                     FROM accounts WHERE account_type = 'SAVINGS' AND balance > 0 ORDER BY account_id LOOP
                PERFORM pg_temp.post(gen_random_uuid(),
                    format('INT_%s_ACC_%s', to_char(month_start - INTERVAL '1 month', 'YYYY_MM'), e.account_id),
                    e.acct, NULL, 'INTEREST_CREDIT', 'CREDIT', e.interest,
                    'Interest ' || to_char(month_start - INTERVAL '1 month', 'YYYY-MM'),
                    month_start + INTERVAL '5 minutes');
            END LOOP;
        END IF;

        FOR e IN SELECT * FROM event WHERE at >= month_start AND at < month_start + INTERVAL '1 month'
                 ORDER BY at, narration LOOP
            n := n + 1;
            ref := gen_random_uuid();
            IF e.src IS NULL THEN
                PERFORM pg_temp.post(ref, 'SEED_' || n, e.dst, NULL, 'DEPOSIT', 'CREDIT', e.amount, e.narration, e.at);
            ELSIF e.dst IS NULL THEN
                PERFORM pg_temp.post(ref, 'SEED_' || n, e.src, NULL, 'WITHDRAWAL', 'DEBIT', e.amount, e.narration, e.at);
            ELSE
                PERFORM pg_temp.post(ref, 'SEED_' || n || '_OUT', e.src, e.dst, 'TRANSFER_OUT', 'DEBIT', e.amount, e.narration, e.at);
                PERFORM pg_temp.post(ref, 'SEED_' || n || '_IN', e.dst, e.src, 'TRANSFER_IN', 'CREDIT', e.amount, e.narration, e.at);
            END IF;
        END LOOP;
    END LOOP;

    UPDATE accounts SET status = 'FROZEN' WHERE account_number = '100000000005';
    UPDATE accounts SET status = 'CLOSED' WHERE account_number = '100000000006';

    -- Self-check: every event posted, balances equal their ledgers, transfers cancel out, a closed account is empty.
    IF n <> (SELECT count(*) FROM event) THEN
        RAISE EXCEPTION 'Seed check failed: posted % of % events', n, (SELECT count(*) FROM event);
    END IF;
    IF EXISTS (
        SELECT 1 FROM accounts a
        LEFT JOIN transactions t ON t.account_id = a.account_id
        GROUP BY a.account_id
        HAVING a.balance <> coalesce(sum(CASE t.direction WHEN 'CREDIT' THEN t.amount ELSE -t.amount END), 0)
            OR (a.status = 'CLOSED' AND a.balance <> 0)
    ) OR (SELECT sum(CASE direction WHEN 'CREDIT' THEN amount ELSE -amount END)
          FROM transactions WHERE transaction_type LIKE 'TRANSFER%') <> 0 THEN
        RAISE EXCEPTION 'Seed check failed: balances do not match the ledger';
    END IF;
END $$;

SELECT a.account_number, c.full_name, c.email, a.account_type, a.status, a.balance
FROM accounts a JOIN customers c USING (customer_id) ORDER BY 1;
COMMIT;
