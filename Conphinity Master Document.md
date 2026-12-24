# Conphinity Immutables - Business rules, ps, tech stack, phase wise build
## Documentation Index
This documentation set for **Conphinity** is split across three files that serve as the single source of truth for building the application:

* **Conphinity Immutables - Business rules, ps, tech stack, phase wise build (this file):** Defines the problem statement scope, the Java 17+, Spring Boot, Spring Data JPA, Angular, TypeScript, PostgreSQL, and Git tech stack, the non-negotiable business and security immutables, the three-phase build plan, and the project abstract.  
* **Conphinity - SysDes, DB Schema and API Contracts:** Covers the high-security system architecture, load balancing, path routing, authentication and RBAC/IDOR rules, six-page Angular UI layout, PostgreSQL table and index specifications, required dependencies, and REST API contracts through Phase 2.  
* **Conphinity - Classes, Files and SQL Migration Scripts:** Provides the concrete backend and frontend class/file structure, responsibilities, and Flyway SQL migration scripts (V1\__init_schema.sql and V2\__indexes_and_permissions.sql).

**PS and Tech Stack -** 

Java + Angular - "Banking Account & Transaction System"  
Business objective: Build a simplified core-banking app where customers hold accounts, perform deposits/withdrawals/transfers, and view statements - the same fundamentals every real banking system builds on.  
Scope of work:  
- Customer onboarding: create customer, open savings/current account  
- Transactions: deposit, withdraw, fund transfer between accounts (with balance validation - no overdraft)  
- Transaction history / mini-statement per account  
- Interest calculation job for savings accounts (simple monthly interest)  
- Admin view: list all customers/accounts, freeze/close an account  
- SQL: running balance via window functions, monthly interest report, top-N accounts by transaction volume  

Expected deliverables: Spring Boot REST APIs, Angular UI (customer dashboard, transaction forms, statement view, admin panel), PostgreSQL/MySQL schema with proper constraints (no negative balances), unit tests, architecture note, demo.  
Tech stack: Java 17+, Spring Boot, Spring Data JPA, Angular, TypeScript, PostgreSQL/MySQL, Git.

## Abstract
**Project Abstract: Conphinity - Core Banking & Transaction System**

**Conphinity** is a simplified, security-first core-banking application built with **Java 17+**, **Spring Boot**, **Spring Data JPA**, **Angular**, **TypeScript**, and **PostgreSQL**, designed around enterprise banking guarantees of data integrity, concurrency safety, and auditability. Rather than treating balances as mutable floating-point numbers or trusting client-side checks, the system models financial state around an append-only transaction ledger (transactions), exact NUMERIC(19, 4) / BigDecimal arithmetic (RoundingMode.HALF_EVEN), database-level non-negative balance constraints, and two-legged double-entry transfers linked by a shared reference_id.

Across a structured three-phase roadmap, Conphinity covers customer onboarding and SAVINGS/CURRENT account lifecycle management (ACTIVE, FROZEN, CLOSED), deposits, withdrawals, and overdraft-free fund transfers protected by idempotency keys, pessimistic row locking with deterministic lock ordering, and server-side role-based access control (CUSTOMER and ADMIN) with ownership enforcement. It also includes scheduled and manual-trigger monthly simple-interest calculation for active savings accounts, PostgreSQL analytical queries (window-function running balances, monthly interest reports, and DENSE_RANK() top-N transaction volume rankings), a six-page Angular interface, and a planned AI extension layer for natural-language statement Q\&A and admin anomaly/risk flagging.

## Business Logic & Security Immutables
* **Balance vs. Ledger Consistency:** The accounts.balance column is a fast cached balance, while transactions is the immutable source of truth (UPDATE and DELETE revoked at the PostgreSQL role level). Always update both inside the same @Transactional boundary, use BigDecimal (RoundingMode.HALF_EVEN) with NUMERIC(19, 4), and reject zero or negative amounts (amount.compareTo(BigDecimal.ZERO) > 0).  
* **State Rules Before Money Moves:** Validate account status (ACTIVE, FROZEN, CLOSED) on the server before any debit, credit, or transfer. Block all transactions on FROZEN and CLOSED accounts, and permit CLOSED only when balance.compareTo(BigDecimal.ZERO) == 0.  
* **Transfer Atomicity, Privacy & Reversals:** A fund transfer must create both TRANSFER_OUT (DEBIT) and TRANSFER_IN (CREDIT) under one reference_id, or roll back completely on error. Never mutate or delete posted rows-post a new REVERSAL entry instead. Omit destinationBalance from transfer responses so senders cannot view another customer's balance.  
* **Idempotency & Concurrency:** Enforce a unique idempotency_key (scoped per leg) so retries never double-post. Lock accounts in deterministic account_id order (Math.min then Math.max) with PESSIMISTIC_WRITE during transfers to prevent deadlocks and overdraft race conditions.  
* **Interest Calculation Edge Cases:** Apply simple monthly interest to the month-end balance, for months that have ended, and only to ACTIVE SAVINGS accounts (not CURRENT, FROZEN, or CLOSED), handle zero-balance accounts cleanly, guard scheduled/manual runs with a per-account, per-month idempotency key, and coordinate multi-instance runs via ShedLock.  
* **Server-Side RBAC & IDOR Defense:** Enforce two roles-CUSTOMER and ADMIN-via Spring Security (@PreAuthorize) and stateless JWTs (BCrypt password hashing, token expiration, and logout revocation). Verify account ownership (account.customerId == currentUser.customerId) on every customer endpoint so attackers cannot tamper with URL IDs or client-side Angular guards.  
* **Input Validation, Safe Errors & Audit Logging:** Validate all DTOs with Jakarta Bean Validation, use parameterized JPA/native SQL queries exclusively to block SQL injection, and rely on Angular's built-in DOM sanitization against XSS. Return generic, non-leaky error messages via @RestControllerAdvice while recording logins, failures, freezes, closures, and interest runs in audit_logs.

## 3-Phase Build Plan (Java 17+, Spring Boot, Angular, PostgreSQL)
### Phase 1: Base Setup (Contracts, Security Skeleton & Box-Style UI)
* Set up the PostgreSQL schema (users, customers, accounts, transactions, audit_logs) with CHECK constraints (balance >= 0, amount > 0, valid enums, unique idempotency keys) and Flyway migrations.  
* Configure Spring Boot layers (Controller, Service, Repository, Java record DTOs), Spring Security with BCrypt + JWT authentication, two-role RBAC (CUSTOMER, ADMIN), and @RestControllerAdvice for safe, standardized error responses.  
* Build a barebones, box-style Angular scaffold covering the **6 core pages** (/login, /dashboard, /transactions, /accounts/:accountId/statement, /admin/accounts, /admin/reports) with AuthGuard, RoleGuard, and basic forms/tables to verify end-to-end API wiring.

### Phase 2: Full Problem Statement (Core Deliverable)
* Implement pessimistic locking with deterministic lock ordering, idempotency checks, server-side ownership (IDOR) validation, account state transitions, audit_logs recording, and the scheduled + manual-trigger monthly interest job.  
* Implement the three native PostgreSQL analytical queries (window-function running balance statement, monthly interest report, and DENSE_RANK() top-N accounts by transaction volume) along with JUnit 5/Mockito unit tests, RBAC/IDOR security tests, and a multi-threaded concurrency test.  
* Complete the polished 6-page Angular UI: reactive transaction forms with client-side balance and double-submit guards (attaching Idempotency-Key UUIDs via HTTP interceptor), filterable statement view, and admin management/reporting panels.  
* Configure reverse-proxy routing, TLS/security headers, rate limiting on /auth/login and /transfers, and least-privilege PostgreSQL permissions for deployment readiness.

### Phase 3: AI-Centric Layer (Next-Gen Extensions)
* **Statement AI Overview / Q\&A:** Add a natural-language query bar on the Statement page so customers can ask questions (e.g., spending totals or recent transfers) grounded strictly in their own authorized, retrieved transaction rows.  
* **Admin Risk Flag & RAG Copilot:** Flag high-velocity withdrawal bursts on the Admin Top-N Volume view with a concise AI risk summary recommending review/freeze actions, and optionally add a RAG assistant grounded in the architecture note and banking rules.

# Conphinity - SysDes, DB Schema and API Contracts
## Part 1: High-Security System Design (Conphinity)
To secure Conphinity against web, network, and business-logic attacks, separate the system into isolated network tiers so the database and internal APIs are never directly reachable from the public internet.

## Request & Data Flow
Client (Angular SPA) → CDN / WAF → Reverse Proxy & Load Balancer (Nginx / AWS ALB) → Stateless Spring Boot App Cluster → PostgreSQL (Primary + Read Replica)

## Core System Design & Security Principles
* **Perimeter Defense & TLS Termination:** Place a Web Application Firewall (WAF) in front of the Load Balancer to block automated SQLi/XSS payloads and DDoS bursts before they hit your application servers. Terminate **HTTPS (TLS 1.3)** at the Load Balancer and enforce HSTS, X-Frame-Options: DENY, and Content Security Policy (CSP) headers  

* **Load Balancing & Path-Based Routing:**  
  * Use a Layer-7 Load Balancer (e.g., Nginx or cloud ALB) to distribute traffic across multiple Spring Boot instances using **Round-Robin** or **Least Connections**.  
  * **Routing Rules:** Serve the static Angular build from a CDN or Nginx root (/), route /api/v1/\*\* to the Spring Boot cluster, and optionally restrict /api/v1/admin/\*\* at the proxy layer to internal/VPN IP ranges in production so admin consoles aren't exposed publicly.
  * **Rate Limiting:** Apply strict per-IP and per-user rate limits at the gateway/proxy-especially on /api/v1/auth/login (brute-force protection) and /api/v1/transfers (velocity abuse).  
* **Stateless Application Tier (Horizontal Scaling):**  
  * Use **stateless JWT authentication** (short-lived access tokens stored in HttpOnly, Secure, SameSite=Strict cookies or memory, plus a token blacklist/revocation store in Redis or PostgreSQL for logout) so any Spring Boot instance can handle any request without sticky sessions.
  * Enforce **Server-Side RBAC & Ownership Checks (IDOR defense)** inside Spring Security and the Service layer, never trusting client-side Angular guards alone.
* **Database Isolation, Locking & Read/Write Splitting:**  
  * Deploy PostgreSQL in a **private subnet** accessible only from the Spring Boot security group.  
  * **Write Path (Primary DB):** All deposits, withdrawals, transfers, and status changes hit the Primary node using pessimistic row locks (SELECT ... FOR UPDATE) and deterministic lock ordering.  
  * **Read Path (Read Replica - Scale Ready):** Heavy analytical queries-such as the Monthly Interest Report and Top-N Volume Report-can be routed to a PostgreSQL Read Replica so reporting load never slows down live financial transactions.  
  * **Least-Privilege DB Roles:** Connect the Spring Boot app using a PostgreSQL role that has INSERT and SELECT on transactions, with UPDATE **and** DELETE **explicitly revoked** to enforce ledger immutability at the engine level.  
* **Scheduled Job Coordination:** If running multiple Spring Boot instances behind a load balancer, use **ShedLock** (backed by PostgreSQL) on the @Scheduled monthly interest job so only one node executes the batch run.  
* **Observability & Auditability:** Attach a unique X-Correlation-ID header at the Load Balancer and log every authentication failure, account freeze/close, and transaction event centrally while returning only generic, non-leaky error messages to the client.

## Part 2: Conphinity - Updated DB Schema and API Contracts
## 1. Database Schema & Tables (PostgreSQL)
The schema centers on five tables: users, customers, accounts, transactions, and audit_logs. Every monetary column uses NUMERIC(19, 4) for exact precision, and database CHECK constraints act as the final defense against invalid states or negative balances.

### users Table (Added for RBAC & Authentication)
Stores authentication credentials and role assignments, decoupled from KYC customer profiles so ADMIN users do not require a bank account.

* user_id: Primary key (BIGSERIAL).  
* email: Unique login identifier (VARCHAR(120), UNIQUE NOT NULL).  
* password_hash: BCrypt-hashed password (VARCHAR(255), NOT NULL)-never plain text.  
* role: Access role (VARCHAR(20), NOT NULL, constrained to 'CUSTOMER' or 'ADMIN').  
* is_active: Boolean flag (BOOLEAN, default TRUE) to disable compromised logins.  
* failed_login_attempts: Integer counter (INT, default 0) for brute-force lockout.  
* last_login_at: Timestamp (TIMESTAMPTZ, nullable).  
* created_at: Timestamp (TIMESTAMPTZ, default CURRENT_TIMESTAMP).

### customers Table
Stores onboarded bank customers and basic KYC identity fields.

* customer_id: Primary key (BIGSERIAL) uniquely identifying the customer.  
* user_id: Foreign key (BIGINT, UNIQUE NOT NULL) referencing users(user_id).  
* full_name: Customer's legal name (VARCHAR(120), NOT NULL).  
* email: Unique customer email (VARCHAR(120), UNIQUE NOT NULL).  
* pan_number: Unique Indian PAN identifier (VARCHAR(10), UNIQUE NOT NULL).  
* status: Account holder status (VARCHAR(20), default 'ACTIVE', constrained to 'ACTIVE' or 'INACTIVE').  
* created_at: Timestamp (TIMESTAMPTZ, default CURRENT_TIMESTAMP).

### accounts Table
Represents individual SAVINGS or CURRENT bank accounts owned by a customer, holding the cached balance, interest rate, lifecycle status, and lock version.

* account_id: Primary key (BIGSERIAL) used internally for joins and deterministic lock ordering.  
* account_number: External human-readable account identifier (VARCHAR(20), UNIQUE NOT NULL).  
* customer_id: Foreign key (BIGINT, NOT NULL) referencing customers(customer_id).  
* account_type: Product type (VARCHAR(20), NOT NULL, constrained to 'SAVINGS' or 'CURRENT').  
* status: Lifecycle state (VARCHAR(20), default 'ACTIVE', constrained to 'ACTIVE', 'FROZEN', or 'CLOSED').  
* balance: Current balance (NUMERIC(19, 4), NOT NULL, default 0.0000) protected by CHECK (balance >= 0.0000).  
* interest_rate: Annual interest percentage (NUMERIC(5, 2), NOT NULL, default 0.00), positive for SAVINGS and 0.00 for CURRENT.  
* version: Optimistic concurrency counter (BIGINT, NOT NULL, default 0) supporting JPA @Version.  
* created_at: Timestamp (TIMESTAMPTZ, default CURRENT_TIMESTAMP).

### transactions Table
An append-only ledger (UPDATE and DELETE revoked at DB role level) recording every deposit, withdrawal, transfer leg, and monthly interest credit. A fund transfer creates two rows (TRANSFER_OUT/DEBIT and TRANSFER_IN/CREDIT) sharing one reference_id.

* transaction_id: Primary key (BIGSERIAL) acting as a deterministic sequence tie-breaker.  
* reference_id: Grouping identifier (UUID, NOT NULL) linking both legs of a transfer.  
* idempotency_key: Caller-supplied unique key (VARCHAR(100), UNIQUE NOT NULL, scoped per leg such as \<key>\_OUT, \<key>\_IN, or INT_2026_11_ACC\_\<id>).  
* account_id: Foreign key (BIGINT, NOT NULL) referencing accounts(account_id).  
* counterparty_account_id: Optional foreign key (BIGINT, nullable) referencing accounts(account_id).  
* transaction_type: Event category (VARCHAR(25), NOT NULL, constrained to 'DEPOSIT', 'WITHDRAWAL', 'TRANSFER_OUT', 'TRANSFER_IN', 'INTEREST_CREDIT', or 'REVERSAL').  
* direction: Accounting side (VARCHAR(10), NOT NULL, constrained to 'CREDIT' or 'DEBIT').  
* amount: Positive transaction amount (NUMERIC(19, 4), NOT NULL, CHECK (amount > 0.0000)).  
* narration: Short description or remark (VARCHAR(255)).  
* created_at: Timestamp (TIMESTAMPTZ, default CURRENT_TIMESTAMP).

### audit_logs Table (Added for Security Logging)
Tracks security-sensitive actions for compliance and incident investigation.

* audit_id: Primary key (BIGSERIAL).  
* actor_user_id: Foreign key (BIGINT, nullable) referencing users(user_id).  
* action: Event type (VARCHAR(50), NOT NULL, e.g., 'LOGIN_SUCCESS', 'LOGIN_FAILED', 'ACCOUNT_FROZEN', 'ACCOUNT_CLOSED', 'INTEREST_JOB_RUN').  
* target_entity: Affected resource (VARCHAR(50), e.g., 'ACCOUNT', 'CUSTOMER').  
* target_id: Identifier of the affected resource (VARCHAR(64)).  
* ip_address: Client IP (VARCHAR(45)).  
* details: Non-sensitive metadata (JSONB or TEXT).  
* created_at: Timestamp (TIMESTAMPTZ, default CURRENT_TIMESTAMP).

### Indexes & Analytical SQL Support
* idx_tx_account_date on transactions(account_id, created_at DESC, transaction_id DESC) speeds up mini-statements and window-function running balances.  
* idx_tx_type_date on transactions(transaction_type, created_at) speeds up the Monthly Interest Report.  
* idx_audit_actor_date on audit_logs(actor_user_id, created_at DESC) supports security audits.

## 2. Dependencies & Project Setup
### Backend (Java 17+, Spring Boot, Spring Data JPA, PostgreSQL)
* **Spring Web (spring-boot-starter-web):** REST endpoints and JSON serialization.  
* **Spring Security (spring-boot-starter-security):** Authentication, BCrypt password hashing, CORS, security headers, and @PreAuthorize RBAC enforcement.  
* **JWT Support (jjwt or spring-boot-starter-oauth2-resource-server):** Stateless token issuance, signature verification, and expiration checks.  
* **Spring Data JPA (spring-boot-starter-data-jpa):** Repositories, @Lock(LockModeType.PESSIMISTIC_WRITE), @Version, @Transactional, and parameterized native SQL queries.  
* **Bean Validation (spring-boot-starter-validation):** Strict DTO input validation (@NotNull, @Positive, @Email, @Pattern).  
* **PostgreSQL Driver (org.postgresql:postgresql):** PostgreSQL connectivity and NUMERIC/window-function support.  
* **Flyway (flyway-core, recommended):** Version-controlled, repeatable database schema migrations.  
* **Spring Boot Test (spring-boot-starter-test, spring-security-test):** JUnit 5, Mockito, RBAC tests, and concurrency tests.

### Frontend (Angular, TypeScript)
* **Angular Core, Router, Reactive Forms (@angular/forms):** 6-page modular UI with client-side UX validation and double-submit guards.  
* **Angular HTTP Client & Interceptors (@angular/common/http):** Automatically attaches auth credentials and Idempotency-Key UUIDs, and redirects on 401 Unauthorized.  
* **Route Guards (AuthGuard, RoleGuard):** Prevents unauthenticated users from entering /dashboard or CUSTOMER users from navigating to /admin/\*\* (paired with server-side enforcement).

## 3. API Contracts Through Phase 2
All endpoints are JSON over HTTPS (/api/v1/...). Protected endpoints require a valid JWT (Authorization: Bearer \<token> or HttpOnly cookie) and return 401 Unauthorized if unauthenticated or 403 Forbidden if the role or ownership check fails. Mutating endpoints accept an Idempotency-Key header.

### Authentication & Session (Added)

* **POST /api/v1/auth/register** - Public (Customer Onboarding)
  * **Request:** fullName, email, panNumber, password.  
  * **Response (201 Created):** userId, customerId, fullName, email, role (CUSTOMER), createdAt.  
  * **Errors:** 400 Bad Request on invalid fields/weak password; 409 Conflict if email or panNumber exists.  
* **POST /api/v1/auth/login** - Public
  * **Request:** email, password.  
  * **Response (200 OK):** accessToken (or Set-Cookie), expiresIn, role, customerId (if CUSTOMER).  
  * **Errors:** 401 Unauthorized (generic "Invalid credentials" message-never reveal whether email or password was wrong, or that the account is locked).  
* **POST /api/v1/auth/logout** - Authenticated (CUSTOMER, ADMIN)
  * **Response (204 No Content):** Invalidates current token/session.  
* **GET /api/v1/auth/me** - Authenticated (CUSTOMER, ADMIN)
  * **Response (200 OK):** Current user's userId, email, role, and customerId (if applicable).

### Customer & Account Management
* **GET /api/v1/customers/{customerId}** - CUSTOMER (own customerId only) | ADMIN
  * **Response (200 OK):** Customer profile plus summary list of associated accounts.  
  * **Errors:** 403 Forbidden on IDOR attempt; 404 Not Found if missing.  
* **POST /api/v1/accounts** - CUSTOMER (for self) | ADMIN
  * **Request:** customerId (ignored/derived from token for CUSTOMER), accountType (SAVINGS or CURRENT). Accounts open with a zero balance. interestRate is set by the server (defaults: e.g., 4.00 for SAVINGS, 0.00 for CURRENT).  
  * **Response (201 Created):** accountId, accountNumber, customerId, accountType, status (ACTIVE), balance, interestRate, createdAt.  
  * **Errors:** 422 Unprocessable Entity if customer is inactive.  
* **GET /api/v1/accounts/{accountId}** - CUSTOMER (owner only) | ADMIN
  * **Response (200 OK):** accountId, accountNumber, customerId, accountType, status, balance, interestRate.

### Transactions (Deposit, Withdraw, Fund Transfer)
* **POST /api/v1/accounts/{accountId}/deposits** - CUSTOMER (owner only)
  * **Request:** amount (> 0), optional narration.  
  * **Response (201 Created):** transactionId, referenceId, accountId, transactionType (DEPOSIT), direction (CREDIT), amount, resultingBalance, createdAt.  
  * **Errors:** 403 Forbidden if not owner; 422 Unprocessable Entity if account is FROZEN/CLOSED; 400 Bad Request if amount \<= 0.  
* **POST /api/v1/accounts/{accountId}/withdrawals** - CUSTOMER (owner only)
  * **Request:** amount (> 0), optional narration.  
  * **Response (201 Created):** transactionId, referenceId, accountId, transactionType (WITHDRAWAL), direction (DEBIT), amount, resultingBalance, createdAt.  
  * **Errors:** 403 Forbidden if not owner; 422 Unprocessable Entity if FROZEN/CLOSED or balance \< amount.  
* **POST /api/v1/transfers** - CUSTOMER (must own sourceAccountId)
  * **Request:** sourceAccountId, destinationAccountNumber (12 digits), amount (> 0), optional narration.  
  * **Response (201 Created):** referenceId, sourceAccountId, destinationAccountNumber, amount, sourceBalance, status (COMPLETED), createdAt *(note: omit* destinationBalance *so the sender cannot see another customer's balance)*.  
  * **Errors:** 400 Bad Request on self-transfer or amount \<= 0; 403 Forbidden if caller doesn't own sourceAccountId; 422 Unprocessable Entity if either account is not ACTIVE or funds are insufficient.

### Transaction History & Statement (Window Function)
* **GET /api/v1/accounts/{accountId}/statement** - CUSTOMER (owner only) | ADMIN
  * **Query Params:** Optional fromDate, toDate, page, size.  
  * **Response (200 OK):** Account summary (accountId, accountNumber, currentBalance) and ordered list of entries containing transactionId, referenceId, createdAt, transactionType, direction, amount, runningBalance, and narration.

### Monthly Interest Job & Reports
* **POST /api/v1/admin/jobs/monthly-interest** - ADMIN only
  * **Query / Body Params:** Optional billingMonth (YYYY-MM). It must have ended. Defaults to last month.  
  * **Behavior:** Calculates simple monthly interest on the month-end ledger balance (balance \* interestRate / (12 \* 100) with HALF_EVEN rounding) for eligible ACTIVE SAVINGS accounts and posts idempotent INTEREST_CREDIT entries.  
  * **Response (200 OK):** runId, billingMonth, accountsProcessed, totalInterestCredited, skippedAlreadyProcessed, accountsFailed.  
* **GET /api/v1/reports/monthly-interest** - ADMIN only
  * **Query Params:** Optional month (YYYY-MM).  
  * **Response (200 OK):** Rows with interestMonth, accountNumber, customerName, interestRate, totalInterestCredited, and creditEvents.  
* **GET /api/v1/reports/top-accounts** - ADMIN only
  * **Query Params:** limit (default 5 or 10).  
  * **Response (200 OK):** Ranked list (volumeRank via DENSE_RANK()) with accountId, accountNumber, customerName, accountType, transactionCount, and totalVolume.

### Admin Operations
* **GET /api/v1/admin/customers** - ADMIN only
  * **Response (200 OK):** Array of customer records with account counts.  
* **GET /api/v1/admin/accounts** - ADMIN only
  * **Query Params:** Optional status, accountType.  
  * **Response (200 OK):** Array of all accounts with customer info, balances, and statuses.  
* **PATCH /api/v1/admin/accounts/{accountId}/status** - ADMIN only
  * **Request:** status (ACTIVE, FROZEN, or CLOSED), optional reason.  
  * **Response (200 OK):** Updated accountId, accountNumber, status, balance.  
  * **Errors:** 422 Unprocessable Entity if attempting to close an account with balance > 0.0000 or reopen a CLOSED account.

# Conphinity - Classes, Files and SQL Migration Scripts
## 1. Backend Breakdown (Spring Boot, Java 17+, PostgreSQL)
Base package: com.conphinity.bank

```text
src/main/java/com/conphinity/bank/
├── ConphinityBankApplication.java
├── config/
│   ├── SecurityConfig.java
│   ├── SchedulerConfig.java
│   └── AuditConfig.java
├── security/
│   ├── JwtService.java
│   ├── JwtAuthenticationFilter.java
│   ├── CustomUserDetailsService.java
│   ├── UserPrincipal.java
│   └── TokenBlacklistService.java
├── model/
│   ├── enums/
│   │   ├── Role.java
│   │   ├── CustomerStatus.java
│   │   ├── AccountType.java
│   │   ├── AccountStatus.java
│   │   ├── TransactionType.java
│   │   └── Direction.java
│   └── entity/
│       ├── User.java
│       ├── Customer.java
│       ├── Account.java
│       ├── Transaction.java
│       └── AuditLog.java
├── dto/
│   ├── auth/         (RegisterRequest, LoginRequest, AuthResponse, UserMeResponse)
│   ├── customer/     (CustomerResponse)
│   ├── account/      (OpenAccountRequest, AccountResponse, UpdateAccountStatusRequest)
│   ├── transaction/  (DepositWithdrawRequest, TransferRequest, TransactionResponse, TransferResponse)
│   ├── statement/    (StatementResponse, StatementEntryDto)
│   └── report/       (InterestRunResponse, MonthlyInterestReportDto, TopAccountVolumeDto)
├── repository/
│   ├── UserRepository.java
│   ├── CustomerRepository.java
│   ├── AccountRepository.java
│   ├── TransactionRepository.java
│   └── AuditLogRepository.java
├── service/
│   ├── AuthService.java
│   ├── CustomerService.java
│   ├── AccountService.java
│   ├── TransactionService.java
│   ├── StatementService.java
│   ├── InterestService.java
│   ├── ReportService.java
│   └── AuditLogService.java
├── job/
│   └── MonthlyInterestJob.java
├── controller/
│   ├── AuthController.java
│   ├── CustomerController.java
│   ├── AccountController.java
│   ├── TransactionController.java
│   ├── AdminController.java
│   └── ReportController.java
└── exception/
    ├── GlobalExceptionHandler.java
    ├── ApiErrorResponse.java
    ├── ResourceNotFoundException.java
    ├── InsufficientBalanceException.java
    ├── InvalidAccountStateException.java
    ├── DuplicateResourceException.java
    └── UnauthorizedAccessException.java

src/main/resources/
├── application.yml
└── db/migration/
    ├── V1__init_schema.sql
    └── V2__indexes_and_permissions.sql

src/test/java/com/conphinity/bank/
├── service/TransactionServiceTest.java
├── service/InterestServiceTest.java
├── security/RbacAndIdorSecurityTest.java
└── integration/TransferConcurrencyIntegrationTest.java
```

### Key Backend Classes & Responsibilities
* **config/ & security/**
  * SecurityConfig: Configures stateless JWT sessions, BCryptPasswordEncoder, CORS for the Angular origin, security headers, @EnableMethodSecurity for @PreAuthorize, and public vs. protected route matchers (/api/v1/auth/login, /register public; /api/v1/admin/\*\* and /api/v1/reports/\*\* restricted to ADMIN).  
  * JwtService & JwtAuthenticationFilter: Generates/validates signed JWTs with expiration, extracts userId/role, and checks TokenBlacklistService so logged-out tokens are rejected.
  * UserPrincipal: Implements UserDetails, carrying userId, customerId (if CUSTOMER), email, and Role into the security context for server-side IDOR checks.  
* **model/entity/ & model/enums/**
  * User, Customer, Account, Transaction, AuditLog: JPA entities mapped directly to the PostgreSQL tables.  
  * Account: Uses BigDecimal for balance and interestRate, @Version on version, and helper methods (isActive(), canClose()).  
  * Transaction: Append-only entity (no setters for mutating posted amounts/directions) with unique idempotencyKey and referenceId.  
* **dto/ (Java 17 record classes)**
  * Immutable request/response contracts decoupled from JPA entities.  
  * Request records carry Jakarta Bean Validation annotations (@NotBlank, @Email, @Pattern for PAN, @Positive for amount).  
  * TransferResponse intentionally omits destinationBalance to protect counterparty privacy.  
* repository/  
  * AccountRepository: Declares @Lock(LockModeType.PESSIMISTIC_WRITE) on findByIdForUpdate(Long accountId) for row-level locking during balance mutations, plus filter queries for Admin views.  
  * TransactionRepository: Contains existsByIdempotencyKey(String key) and the three **parameterized native PostgreSQL queries**:  
    1. findStatementWithRunningBalance(...) using SUM(...) OVER (PARTITION BY ... ORDER BY transaction_id ASC).  
    2. findMonthlyInterestReport(...) grouping INTEREST_CREDIT by billing month, taken from the INT_YYYY_MM key.  
    3. findTopAccountsByVolume(int limit) using DENSE_RANK().  
* service/  
  * AuthService: Handles registration (creates User + Customer atomically), login with failed-attempt tracking, and logout token revocation; logs events via AuditLogService.  
  * AccountService: Opens SAVINGS/CURRENT accounts (with server-enforced default interest rates), enforces ownership checks (validateOwnership(account, principal)), and handles Admin FREEZE/UNFREEZE/CLOSE transitions (blocking close if balance > 0 or reopening CLOSED).  
  * TransactionService: Core financial engine inside @Transactional(isolation = Isolation.READ_COMMITTED). Checks idempotency, enforces ACTIVE status, locks accounts in deterministic order (Math.min, Math.max) for transfers, validates balance >= amount, updates Account.balance, and inserts single or double-entry Transaction rows.  
  * InterestService: Queries ACTIVE SAVINGS accounts, computes month-end balance \* rate / 1200 with RoundingMode.HALF_EVEN, and posts INTEREST_CREDIT entries using deterministic idempotency keys (INT_YYYY_MM_ACC\_\<id>).  
  * StatementService & ReportService: Enforce ownership/admin checks and map native SQL projections into DTOs.  
  * AuditLogService: Persists security-sensitive actions (LOGIN_FAILED, ACCOUNT_FROZEN, ACCOUNT_CLOSED, INTEREST_JOB_RUN) with actor ID and client IP.  
* **job/ & exception/**
  * MonthlyInterestJob: @Scheduled(cron = "0 5 0 1 \* ?"), billing the previous month, guarded by @SchedulerLock (ShedLock) calling InterestService.  
  * GlobalExceptionHandler (@RestControllerAdvice): Maps domain/validation/security exceptions to clean HTTP status codes (400, 401, 403, 404, 409, 422, 500) and generic client-safe messages while logging full stack traces internally.
* test/  
  * TransactionServiceTest & InterestServiceTest: JUnit 5 + Mockito tests for overdraft rejection, frozen/closed blocks, self-transfer rejection, idempotency, and HALF_EVEN rounding.  
  * RbacAndIdorSecurityTest: MockMvc tests verifying CUSTOMER cannot hit /api/v1/admin/\*\* or read another customer's account/statement.  
  * TransferConcurrencyIntegrationTest: Multi-threaded ExecutorService test firing simultaneous withdrawals/transfers to assert zero overdrafts and zero deadlocks.

## 2. Frontend Breakdown (Angular, TypeScript)
Base directory: src/app/  

```text
src/app/
├── app.routes.ts
├── app.config.ts
├── core/
│   ├── models/
│   │   ├── auth.model.ts
│   │   ├── account.model.ts
│   │   ├── transaction.model.ts
│   │   └── report.model.ts
│   ├── services/
│   │   ├── auth.service.ts
│   │   ├── account.service.ts
│   │   ├── transaction.service.ts
│   │   └── admin.service.ts
│   ├── interceptors/
│   │   ├── auth.interceptor.ts
│   │   ├── idempotency.interceptor.ts
│   │   └── error.interceptor.ts
│   └── guards/
│       ├── auth.guard.ts
│       └── role.guard.ts
├── shared/
│   ├── components/
│   │   ├── navbar/navbar.component.ts
│   │   ├── toast/toast.component.ts
│   │   └── status-badge/status-badge.component.ts
│   └── validators/
│       └── balance.validator.ts
└── features/
    ├── auth/
    │   └── login-register.component.ts          (Page 1: /login)
    ├── dashboard/
    │   ├── customer-dashboard.component.ts      (Page 2: /dashboard)
    │   └── open-account-modal.component.ts
    ├── transactions/
    │   └── transactions.component.ts            (Page 3: /transactions)
    ├── statement/
    │   └── account-statement.component.ts       (Page 4: /accounts/:accountId/statement)
    └── admin/
        ├── admin-accounts.component.ts          (Page 5: /admin/accounts)
        └── admin-reports.component.ts           (Page 6: /admin/reports)
```

### Key Frontend Files & Responsibilities
* **core/interceptors/ & core/guards/**
  * auth.interceptor.ts: Attaches auth credentials/Bearer token to /api/v1/\*\* requests and redirects to /login on 401 Unauthorized.  
  * idempotency.interceptor.ts: Attaches the Idempotency-Key UUID header on account opening, deposits, withdrawals, and transfers. Each form submission gets one key, and a payment with no confirmed result keeps its key for retries.  
  * error.interceptor.ts: Catches API errors and pushes safe server messages into the global ToastComponent.  
  * auth.guard.ts & role.guard.ts: Restricts routes based on login state and CUSTOMER vs. ADMIN role.  
* **core/services/ & shared/**
  * auth.service.ts, account.service.ts, transaction.service.ts, admin.service.ts: Typed HttpClient wrappers matching every Phase 2 API contract.  
  * balance.validator.ts: Custom Angular Reactive Forms validator ensuring amount > 0 and amount \<= selectedAccount.balance for withdrawals/transfers (UX guard backed by server validation).  
* **features/ (The 6 Pages)**
  * LoginRegisterComponent (/login): Toggleable login and customer onboarding forms; routes to /dashboard or /admin/accounts by role.  
  * CustomerDashboardComponent (/dashboard): Displays account cards (number, type, status, balance) and launches OpenAccountModalComponent.  
  * TransactionsComponent (/transactions): Tabbed Deposit, Withdraw, and Transfer reactive forms with isSubmitting double-click lock and balance validation.  
  * AccountStatementComponent (/accounts/:accountId/statement): Date-range filter and paginated table rendering server-computed runningBalance.  
  * AdminAccountsComponent (/admin/accounts): Filterable customer/account tables with Freeze, Unfreeze, and Close actions plus confirmation prompts.  
  * AdminReportsComponent (/admin/reports): Manual Monthly Interest Job trigger button + result summary, Monthly Interest Report table, and Top-N Volume table with configurable N.

**SQL Schema flyway migration scripts**

## src/main/resources/db/migration/V1\__init_schema.sql

```sql
-- ============================================================================
-- Conphinity Core Banking - V1 Initial Schema (PostgreSQL)
-- ============================================================================

CREATE TABLE users (
    user_id BIGSERIAL PRIMARY KEY,
    email VARCHAR(120) UNIQUE NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL CHECK (role IN ('CUSTOMER', 'ADMIN')),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    failed_login_attempts INT NOT NULL DEFAULT 0 CHECK (failed_login_attempts >= 0),
    last_login_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE customers (
    customer_id BIGSERIAL PRIMARY KEY,
    user_id BIGINT UNIQUE NOT NULL REFERENCES users(user_id),
    full_name VARCHAR(120) NOT NULL,
    email VARCHAR(120) UNIQUE NOT NULL,
    pan_number VARCHAR(10) UNIQUE NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'INACTIVE')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE accounts (
    account_id BIGSERIAL PRIMARY KEY,
    account_number VARCHAR(20) UNIQUE NOT NULL,
    customer_id BIGINT NOT NULL REFERENCES customers(customer_id),
    account_type VARCHAR(20) NOT NULL CHECK (account_type IN ('SAVINGS', 'CURRENT')),
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'FROZEN', 'CLOSED')),
    balance NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    interest_rate NUMERIC(5, 2) NOT NULL DEFAULT 0.00 CHECK (interest_rate >= 0.00),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_no_negative_balance CHECK (balance >= 0.0000)
);

CREATE TABLE transactions (
    transaction_id BIGSERIAL PRIMARY KEY,
    reference_id UUID NOT NULL,
    idempotency_key VARCHAR(100) UNIQUE NOT NULL,
    account_id BIGINT NOT NULL REFERENCES accounts(account_id),
    counterparty_account_id BIGINT REFERENCES accounts(account_id),
    transaction_type VARCHAR(25) NOT NULL CHECK (
        transaction_type IN (
            'DEPOSIT',
            'WITHDRAWAL',
            'TRANSFER_OUT',
            'TRANSFER_IN',
            'INTEREST_CREDIT',
            'REVERSAL'
        )
    ),
    direction VARCHAR(10) NOT NULL CHECK (direction IN ('CREDIT', 'DEBIT')),
    amount NUMERIC(19, 4) NOT NULL CHECK (amount > 0.0000),
    narration VARCHAR(255),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE audit_logs (
    audit_id BIGSERIAL PRIMARY KEY,
    actor_user_id BIGINT REFERENCES users(user_id),
    action VARCHAR(50) NOT NULL,
    target_entity VARCHAR(50),
    target_id VARCHAR(64),
    ip_address VARCHAR(45),
    details JSONB,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Distributed lock table for ShedLock (prevents duplicate monthly interest runs across replicas)
CREATE TABLE shedlock (
    name VARCHAR(64) PRIMARY KEY,
    lock_until TIMESTAMPTZ NOT NULL,
    locked_at TIMESTAMPTZ NOT NULL,
    locked_by VARCHAR(255) NOT NULL
);
```

## src/main/resources/db/migration/V2\__indexes_and_permissions.sql

```sql
-- ============================================================================
-- Conphinity Core Banking - V2 Performance Indexes & Least-Privilege Roles
-- ============================================================================

-- 1. Operational & Analytical Indexes
CREATE INDEX idx_accounts_customer_id
    ON accounts (customer_id);

CREATE INDEX idx_accounts_status_type
    ON accounts (status, account_type);

-- Powers mini-statements & window-function running balance queries
CREATE INDEX idx_tx_account_date
    ON transactions (account_id, created_at DESC, transaction_id DESC);

-- Powers Monthly Interest Report filtering
CREATE INDEX idx_tx_type_date
    ON transactions (transaction_type, created_at);

-- Links debit & credit legs of a transfer quickly
CREATE INDEX idx_tx_reference_id
    ON transactions (reference_id);

-- Powers security audit queries by actor
CREATE INDEX idx_audit_actor_date
    ON audit_logs (actor_user_id, created_at DESC);

-- 2. Least-Privilege Application Role (Immutable Ledger Enforcement)
-- Flyway runs as the migration/owner user; Spring Boot connects as 'conphinity_app'.
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'conphinity_app') THEN
        CREATE ROLE conphinity_app LOGIN PASSWORD 'change_me_in_env';
    END IF;
END
$$;

GRANT USAGE ON SCHEMA public TO conphinity_app;

-- Mutable operational tables
GRANT SELECT, INSERT, UPDATE ON users, customers, accounts, shedlock TO conphinity_app;

-- Append-only tables: explicitly disallow UPDATE, DELETE, and TRUNCATE
GRANT SELECT, INSERT ON transactions, audit_logs TO conphinity_app;
REVOKE UPDATE, DELETE, TRUNCATE ON transactions, audit_logs FROM conphinity_app;

-- Sequence access for BIGSERIAL inserts
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO conphinity_app;
```

**Note for local/prod setup:** Run Flyway migrations with your schema-owner credentials (spring.flyway.user / spring.flyway.password), and point the main Spring Boot datasource (spring.datasource.username) to conphinity_app with the password injected via environment variables.
