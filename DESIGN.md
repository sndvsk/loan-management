# Design notes (short)

The key decisions and where they live. (A fuller version with full reasoning exists locally but is
git-ignored — happy to share on request.)

**Framing:** an internal tool for analysts to *simulate* loan scenarios — so the repayment math gets
the clean, tested, extensible design, and the rest is chosen for clarity.

## Decisions

- **Strategy pattern for repayment models.** One self-contained class per model behind a common
  interface, indexed by a Spring-injected factory — adding a model is a new class only.
  → `schedule/RepaymentScheduleGenerator.java`, `schedule/ScheduleGeneratorFactory.java:22`,
  `schedule/impl/*ScheduleGenerator.java:23`.
- **A `Money` value type over `BigDecimal`** (scale per `Currency`, HALF_UP) owns the money
  mechanics — arithmetic, rounding, clamps — so the generators read as the repayment math, not
  `setScale`/`min`/`max` plumbing; **the final period absorbs the rounding residue** so every
  schedule closes at exactly 0 and `sum(principal) == amount`. → `money/Money.java`,
  `money/Currency.java`, `schedule/impl/AnnuityScheduleGenerator.java` (the `period == termMonths` branch).
- **Due dates anchor to the start date's day-of-month** (`startDate.plusMonths(period)`), clamping
  only in shorter months: Jan 31 → Feb 28, then *back* to Mar 31 — the banking convention. A naive
  cumulative `+1 month` would drift to the 28th permanently after the first February; caught in a
  date audit and fixed. → the `due` line in each `schedule/impl/*ScheduleGenerator.java` `generate()`.
- **REST + Swagger, no custom UI; `/simulate` computes without persisting.** → `web/LoanController.java`.
- **Export via a `?format=` enum** (JSON default, CSV, PDF). → `web/ScheduleExporter.java:15`,
  `web/ExportFormat.java`.
- **Validation split:** fixed structural rules on the DTO, configurable realistic maxima in code.
  → `web/dto/LoanRequest.java:15` (`@Digits`/`@DecimalMin`), `service/LoanValidator.java:47`,
  `application.yml:41` (`loan.limits.*`).
- **RFC 9457 `ProblemDetail` errors + catch-all** so no input yields a raw 500.
  → `web/ApiExceptionHandler.java`.
- **PostgreSQL via Docker Compose** (real persistence + MVCC); Testcontainers for integration tests.
  → `docker-compose.yml`, `application.yml`, `test/java/loan/TestcontainersConfiguration.java`.
- **Optimistic locking (`@Version`) + `@Transactional`;** a concurrent stale update → 409.
  → `domain/Loan.java:35`, `service/LoanService.java:25` (tx boundaries).
- **Externalized messages** (single seam for i18n). → `application.yml` (`loan.messages.*`),
  `config/LoanMessages.java`.

## How I built this — process & thinking

Core-first, in stages, verifying at each step:

- **Started from a written plan, not code.** I first settled the stack, structure, and key logic
  (Java 25 LTS, Spring Boot 4.1, Maven wrapper, Strategy pattern, `BigDecimal` money, Swagger,
  records + Lombok) and confirmed the pinned versions actually resolve before writing anything.
- **Built in dependency order:** scaffold → domain (enums + entity) → schedule generators (Strategy +
  factory) → web layer (DTOs, mapper, service, controller, errors) → tests → Docker/README, running
  the tests after each stage instead of batching failures.
- **The calculation core was the priority.** The three schedule generators came first and got the most
  attention, including the rounding fix that makes every schedule close at exactly zero. I checked the
  math three independent ways: a separate from-scratch implementation, a real published mortgage figure
  (200k / 4.5% / 30y → €1013.37), and tests that assert the must-hold rules (principal sums to the
  loan, balance ends at 0) across tricky inputs — penny amounts, 0%/100% rates, a 1-month term, 100M.
- **Then, once the core was solid, I layered on the optional items + some production concerns:** loan
  update, CSV/PDF export behind a `?format=` enum, configurable limits, input hardening with
  consistent `ProblemDetail` errors, safe logging, optimistic locking, and moving from an embedded DB
  to PostgreSQL + Testcontainers.

**Honest scope note.**

- Some of the above — PostgreSQL over an embedded DB, optimistic locking + transactions, a hand-rolled
  PDF exporter, Testcontainers, externalized i18n-ready messages — is **more than this small task
  strictly needs**.
- I added it deliberately: I've spent the last ~2 years mostly in **Go**, so this was also me getting
  back into Java and exercising patterns I'd **used in production before**. Without them the app felt
  too bare, and I wanted to show that thinking once the core was done.
- It's all layered *around* a clean core, so it's easy to separate the essential from the extra. The
  extras are what I'd reach for in a real service; for a 5–6h prototype they're a conscious
  over-reach, not accidental complexity.

## Possible improvements

The brief's required loan fields (type, amount, period, rate, schedule type) are all present; these
are what a real system would grow next, each a fairly isolated extension:

- **Customer/borrower entity (one-to-many).** Today a loan stands alone. The natural next step is a
  `Customer` owning many `Loan`s (`@OneToMany`/`@ManyToOne`), so you can list a customer's loans,
  compute total exposure, and scope access per owner. Pulls in auth + ownership checks with it.
- **Loan lifecycle & immutable terms.** Today `PUT` fully replaces a loan — every field is freely
  editable — which is right for a *simulator*. A real system would give the loan a `status`
  (DRAFT / ACTIVE / PAID_OFF / DEFAULTED) and freeze the core terms (amount, rate, term) once it's
  active: changing them is a restructure, not a field edit.
- **Audit columns.** Track who created/changed each loan and when
  (`created_at`, `updated_at`, `created_by`, `updated_by`) — Spring Data JPA Auditing provides these
  almost for free, and a full change history (every edit as its own row) is Hibernate Envers.
  The kind of traceability a lending product needs.
- **Payment tracking.** Persist the generated schedule and record *actual* payments against it, so
  the system shows planned vs. paid, arrears, and early-repayment recalculation — not just a
  freshly-computed projection each time.
- **Richer repayment modelling.** Variable/stepped or fixed-vs-floating interest (the Strategy seam
  already supports a new generator, or a `rate(period)` provider); a full capitalizing bullet
  (`P·(1+i)^n`); day-count conventions (ACT/365 vs 30/360); grace periods.
- **Per-loan currency.** The `Money`/`Currency` value types already carry per-currency scale and
  rounding; the remaining step is a `currency` field on the loan + DTOs (EUR is assumed today).
- **Schema migrations.** `ddl-auto: update` is fine for a prototype; production would own the schema
  with Flyway/Liquibase.
- **List filtering/sorting**, **authentication**, **per-`LoanType` limits**, **full i18n**
  (`MessageSource` — the message externalization already leaves the seam), and **more export
  formats** (XLSX/HTML) — all small, contained additions.

These are deliberately left out to keep the prototype focused on the calculation core.
