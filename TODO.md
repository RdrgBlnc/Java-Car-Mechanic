# Team TODO

This file is the shared implementation checklist for the remaining project work. Keep the existing Person A behavior working while adding each feature. Every member should add tests for their work, update the relevant documentation, and record AI use honestly in the team's AI usage log.

## Important integration rules

- Preserve the existing package structure under `src/main/java/com/carworkshop/`.
- Reuse the existing enums, exception hierarchy, `ErrorResponse`, `GlobalExceptionHandler`, `AuditService`, `Clock` configuration, entities, repositories, DTO style, and `TestData` helpers where appropriate.
- Do not duplicate exceptions or create a second error-response format.
- Use `BigDecimal` for all money, rates, quotes, invoices, payments, and mechanic-pay calculations. Never use `double` for financial values.
- Use service-layer business rules; keep controllers thin.
- Add repositories and database relationships consistently with the existing JPA entities.
- Add deterministic unit/integration tests for every new rule and keep `mvn test` green.
- Update `README.md`, the user guide, the report, and the AI usage log when a task changes project behavior.
- Coordinate endpoint names, entity relationships, status transitions, and business-code formats before merging work from different members.

## Person B – Repair Orders, Roles, Locking & Reminders

### Implementation tasks

- [x] **B1 – Entities and repositories**
  - Add `RepairOrder`, abstract `RepairJob`, `EngineJob`, `BodyworkJob`, `ElectricalJob`, `WorkLog`, and `RecordLock`.
  - Add repositories and relationships to the existing `Customer`, `Vehicle`, `Mechanic`, `AppUser`, and `Appointment` model where needed.
  - Reuse `RepairOrderStatus` and existing business-code conventions.
  - Add constructors/factories, validation, status rules, and JPA mappings without breaking existing entities.

- [x] **B2 – Current user and access policy**
  - Replace controller/service reliance on direct `X-User-Id` handling with a `UserContext` abstraction.
  - Initially resolve the context from the existing `X-User-Id` header so current requests continue to work.
  - Add an `AccessPolicy` service for role and specialty checks.
  - Keep the header name centralized in `ApiHeaders` until the later Spring Security work by Person D.
  - Update Person A controllers/services and audit calls to use the new context where required.

- [x] **B3 – F2 Repair orders**
  - Open an order for a vehicle.
  - Add engine, bodywork, and electrical jobs.
  - Assign several mechanics to an order/job as required.
  - Log hours through `WorkLog`.
  - Add DTOs, controllers, services, repositories, business codes, validation, and audit calls.

- [x] **B4 – Role and specialty rule**
  - Enforce that a mechanic can edit only jobs matching their own specialty.
  - Return the existing `UnauthorizedActionException`/403 response for forbidden edits.
  - Cover both allowed and forbidden cases in tests.

- [x] **B5 – F8 Locking**
  - Implement `RecordLock` in a `@Transactional` service.
  - Enforce a 15-minute lock timeout.
  - Support acquire, release, expired-lock cleanup/override, and read-only access while another user owns the lock.
  - Use `RecordLockedException` and the existing global error format.
  - Make time testable with the injected `Clock`; do not use uncontrolled `now()` calls in business logic.

- [x] **B6 – F4 Reminders**
  - Add `NotificationSender`.
  - Implement `ConsoleSender` and `DbLogSender`.
  - Add appointment reminders and “car ready” notices.
  - Define how duplicate notifications are avoided and how notification events are persisted/logged.

- [x] **B7 – Tests**
  - Test repair-order creation, jobs, mechanic assignment, and work logs.
  - Test role access: allowed specialty and forbidden specialty.
  - Test locks: locked, released, expired, and read-only behavior.
  - Test appointment reminders and car-ready notices, including sender behavior.

- [x] **B8 – Documentation**
  - Add the Mechanic section to the user guide.
  - Add the locking/read-only section to the report.
  - Update `README.md` with new endpoints and how `UserContext` integrates with the existing header.
  - Add/update IntelliJ HTTP requests for repair orders and locks.
  - Add an AI usage log entry covering B1–B8.

### Required integration changes

- Update the current-user design documented in `docs/report/design-decisions-person-a.md`: the temporary header approach becomes the input to `UserContext`, and Person D may later replace it with Spring Security.
- Update controllers currently reading `X-User-Id` directly so the new abstraction is used consistently.
- Extend `TestData` with repair-order, job, work-log, lock, and user builders for the whole team.
- Ensure new repair-order statuses and transitions do not conflict with existing `RepairOrderStatus`.

## Person C – Spare Parts, Quotes, Invoices & Payments

### Implementation tasks

- [x] **C1 – F5 Stock**
  - Add `SparePart` with stock quantity, reorder/low-stock threshold, and validation.
  - Implement add stock, low-stock warning, reserve, consume, and release operations.
  - Use the existing `InsufficientStockException` and global 422 response mapping.
  - Define whether stock operations are transactional and protect against negative stock/concurrent updates.

- [x] **C2 – Cost entities and repositories**
  - Add `PartUsage`, `Quote`, `Invoice`, and `Payment` entities and repositories.
  - Keep quote, invoice, and payment as separate concepts and records.
  - Use `BigDecimal` with explicit scale/rounding rules for every monetary field.
  - Connect part usage to repair orders/jobs and audit important changes.

- [x] **C3 – F6 Quote versus actual**
  - Calculate quote estimates as labour plus parts estimate.
  - Calculate actual cost as hours × rate plus parts used.
  - Warn/block when actual cost exceeds the approved quote, using `QuoteExceededException` where blocking is required.
  - Record quote/status/cost changes through `AuditService`.

- [x] **C4 – Invoices and payments**
  - Create invoices from completed work without merging invoice state into quote state.
  - Record payments and calculate outstanding balance.
  - Reject invalid amounts, overpayments, and payments for ineligible orders with the existing exception conventions.
  - Define invoice/payment status transitions and audit them.

- [x] **C5 – Tests**
  - Test stock add/reserve/consume/release and insufficient stock.
  - Test quote versus actual calculations, including over-quote behavior.
  - Test outstanding balance, exact payment, partial payment, and overpayment.
  - Test money equality and rounding with values such as `200` and `200.00`.

- [x] **C6 – Dashboard bonus**
  - Add a Thymeleaf dashboard for open orders, today’s appointments, low stock, and outstanding payments.
  - Keep dashboard queries/read models separate from mutation/business services where practical.

- [x] **C7 – Documentation**
  - Add the Parts Manager section to the user guide.
  - Update `README.md` with stock, quote, invoice, payment, and optional dashboard behavior.
  - Add/update HTTP request examples.
  - Add an AI usage log entry covering C1–C7.

### Required integration changes

- Reuse `InsufficientStockException`, `QuoteExceededException`, `AuditService`, `RepairOrder`, `WorkLog`, and mechanic hourly rates rather than introducing parallel concepts.
- Coordinate with Person B on repair-order/job relationships and with Person D on completed/invoiced eligibility for mechanic pay.
- Extend `TestData` with spare-part, quote, invoice, payment, and part-usage builders.
- Document all financial rounding and overpayment rules in the report.

## Person D – Mechanic Pay, Integration, QA & Documentation

### Implementation tasks

- [x] **D1 – Requirements and report structure**
  - Produce the requirements summary, use-case diagram, report skeleton, AI usage log template, and contribution table.
  - Consolidate the individual AI logs and ensure each member describes what they changed and how they tested it.

- [x] **D2 – Payment rules**
  - Add plain-Java `PaymentRule`, `PercentageRule`, and `FixedFeeRule` using `BigDecimal`.
  - Validate rates: reject negative values and percentages above 100% with `InvalidPaymentRuleException`.
  - Add tests for valid rates, negative rates, and values above 100%.

- [x] **D3 – F7 Mechanic pay**
  - Implement the mechanic-pay service.
  - Split shared-order pay by logged hours.
  - Allow payment only for orders that are completed and invoiced.
  - Audit payment-rule changes and pay calculations as required.
  - Coordinate eligibility/status rules with Persons B and C.

- [x] **D4 – F9 Audit log view**
  - Add queries/filtering by repair order, user, and date.
  - Add a read-only controller/service and suitable DTOs.
  - Preserve the existing audit records and `AuditService` write behavior.

- [x] **D5 – Demo data**
  - Add `DataLoader` demo data: one customer with two cars, an engine mechanic, a bodywork technician, approximately ten parts, one order with engine and bodywork jobs, and one user per role.
  - Ensure startup data is safe for the in-memory database and does not create duplicates in repeated application contexts/tests.

- [x] **D6 – Tests**
  - Test mechanic pay eligibility, ineligible orders, and shared-order splits.
  - Test audit-log filtering.
  - Test `DataLoader` context/startup behavior.

- [x] **D7 – Bonuses**
  - [x] Swagger/OpenAPI: springdoc, http://localhost:8080/swagger-ui.html, `X-User-Id` field on every operation (`config/OpenApiConfig`).
  - [x] Web sign-in for the pages (`/login`, user kept in the HTTP session, read by `HeaderUserContext`), web forms for every role, error pages.
  - Deferred: Spring Security with passwords (future work in the report). `UserContext` keeps it a one-class change.
  - [x] Current-user decision updated in the report (§7, §13) and `design-decisions-person-a.md`.

- [x] **D8 – Diagrams and schema**
  - Produce UML class and ER diagrams.
  - Document the final schema, relationships, statuses, and key constraints.

- [x] **D9 – QA lead**
  - [x] 295 test methods in 48 classes (327 test runs), including a real eight-user race on the record lock (`RecordLockConcurrencyTest`) and integration tests of every page and form (`WebPagesTest`, `WebFormsFlowTest`).
  - [x] Run `mvnw clean package` from a fresh clone and write the result and the JaCoCo service coverage in report §12 (11 Dec: 327 tests green, service 93.8%). Repeated on Windows from the final ZIP (11 Dec): build succeeded.
  - [x] Copy `target/site/jacoco` into `docs/coverage/` for the ZIP.
  - [x] Build the JAR and start it on another machine (11 Dec) (`docs/Team10_RunningInstructions.txt`).

- [x] **D10 – Final assembly**
  - [x] Final report `docs/report/report.md` (+ PDF), testing summary, limitations.
  - [x] README, build/run instructions, `docs/Team10_RunningInstructions.txt`.
  - [x] User guide for all roles `docs/user-guide/user-guide.md` (+ PDF) with Finance and Admin sections.
  - [x] Diagrams: domain model and ER (generated PNGs), inheritance diagrams, data structure (`data-structure.md`).
  - [x] Presentation (.pptx) and demo video (5–8 min), submitted separately from the ZIP.

### Required integration changes

- Coordinate with Person B on `UserContext`, roles, completed-order status, and locking.
- Coordinate with Person C on invoice/payment state and quote/payment eligibility.
- Keep `GlobalExceptionHandler`, `ErrorResponse`, audit conventions, and `TestData` unified.
- Do not enable Spring Security until all existing header-based tests and documented flows have been migrated or deliberately preserved.

## Final team checklist

- [x] All tasks above are either completed or explicitly marked as deferred/bonus.
- [x] `mvn clean test` passes with no failures.
- [x] `mvn clean package` produces a runnable JAR.
- [x] The app starts from the documented instructions.
- [x] API requests and user-guide examples match the actual endpoints (157 checked, 11 Dec).
- [x] JaCoCo service coverage is at least 70%.
- [x] No generated files, IDE metadata, secrets, or local databases are committed (`data/` is ignored).
- [x] README, report, diagrams, contribution table, and AI usage logs are complete.
- [x] Final `git status` has only intentional project files.
