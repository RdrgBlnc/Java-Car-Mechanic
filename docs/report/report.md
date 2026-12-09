---
title: "Car Repair Workshop Management System"
subtitle: "CP2 Final Project – Team 10 – Final report"
---

# Car Repair Workshop Management System – Final report

**Team 10:** Nicolas (Person A), Laura (Person B), Rodrigo (Person C), Iciar (Person D)
**Technology:** Java 21, Spring Boot 3.5, Maven, H2 (database file), Spring Data JPA, Thymeleaf, JUnit 5,
Mockito, JaCoCo, springdoc (Swagger UI)
**Repository:** https://github.com/RdrgBlnc/Java-Car-Mechanic.git

## 1. Introduction

A car repair workshop handles customers and their vehicles, mechanics of several specialties, an
appointment calendar, repair orders that several mechanics work on at the same time, a spare-parts
stock, quotes that the customer approves before the work, the final invoice and its payments, and the
pay of the mechanics. Today these live in paper forms and spreadsheets, so double bookings, lost hours,
parts that are not in stock and invoices above the approved quote are common.

We chose the **Car Repair Workshop** topic from the alternatives in the project guide. It keeps every
concept of the main case (patients → customers and vehicles, specialists → mechanics, cases → repair
jobs, budget → quote, specialist payment → mechanic pay, record lock) and adds one difficulty of its
own: **spare-parts stock** that is reserved, used and released and can never go negative.

The result is a Spring Boot application that runs with one command and no setup. It offers:

- a **REST API** under `/api` (documented with Swagger UI) for every feature, where the caller says who
  they are with the `X-User-Id` header;
- **web pages** with a navigation bar and the workshop logo, where a user **signs in** with one of the
  demo users and can do the daily work of their role through forms: register customers and vehicles,
  book appointments, open repair orders, add jobs, log hours, use parts, make quotes, invoice, take
  payments, change the mechanic-pay rule and read the audit log;
- **demo data** loaded at start-up: one user per role, John Smith with two cars, three mechanics of
  different specialties, eleven spare parts and two repair orders (one in progress, one invoiced and
  partly paid).

## 2. Requirements summary

The full list is in `docs/report/requirements.md`; this is the summary.

### Users and roles

| Role | Demo user | Main responsibilities |
|---|---|---|
| RECEPTIONIST | `reception1` | Customers and vehicles, appointments, opens repair orders, quotes and the customer's approval |
| MECHANIC | `engine1`, `body1`, `electric1` | Works only on jobs of their own specialty: logs hours, uses parts, finishes jobs |
| PARTS_MANAGER | `parts1` | Spare-parts catalogue and stock |
| FINANCE | `finance1` | Invoices, payments, hourly rates, mechanic-pay rule and worksheet, audit log |
| ADMIN | `admin1` | Everything, force-releases locks, audit log |

Everybody can read; every change checks the role in the service layer and returns 403 otherwise.

### Functional requirements

| ID | Feature | Summary |
|---|---|---|
| F1 | Customers and vehicles | Register, search and update customers (CUS-0001) and vehicles (VEH-0001); unique licence plate; mileage can only go up |
| F2 | Repair orders | Order per vehicle (RO-1001) with engine, bodywork and electrical jobs, several mechanics, logged hours; life cycle OPEN → QUOTED → APPROVED → IN_PROGRESS → COMPLETED → INVOICED → CLOSED (or CANCELLED) |
| F3 | Appointments | Book, reschedule, confirm, complete, cancel, no-show; no overlapping bookings for a mechanic |
| F4 | Reminders | Reminder 24 h before an appointment and "car ready" notice, to the console and a table, never twice |
| F5 | Spare parts | Catalogue, stock in, low-stock warning, reserve / use / release on jobs, never negative |
| F6 | Quote vs actual | Quote = labour estimate + parts; actual = hours × rate + parts used; warn during the work, block at invoicing; invoice, partial payments, no overpayment |
| F7 | Mechanic pay | Percentage or fixed-fee rule, only completed **and** invoiced orders, split by hours on shared orders |
| F8 | Record locking | One editor per order or job, 15-minute timeout, read-only for everybody else |
| F9 | Audit log | Who changed which cost, quote, rate, status or approval and when, filtered by order, user and date |

## 3. Use cases

The use-case diagram is `docs/diagrams/use-case.puml` (Figure 0, PNG in `docs/diagrams/png/`).

![Figure 0 – Use cases](../diagrams/png/use-case.png)

| Actor | Use cases |
|---|---|
| Receptionist | Register / search / update customer; register vehicle; book / confirm / cancel appointment; open repair order; add jobs and assign mechanics; make and send a quote; record approval or rejection |
| Mechanic | See own jobs; log hours; use spare parts; finish a job; complete the order; take / release the edit lock |
| Parts manager | Add parts; receive stock; change price or reorder level; see low-stock parts |
| Finance | See costs (estimate vs actual); issue invoice; record payment; change hourly rate; configure the pay rule; mechanic-pay worksheet; audit log |
| Admin | Everything above; force-release a lock; audit log |
| Scheduler | Send appointment reminders; delete expired locks; "car ready" notice when an order is completed |

## 4. UML class diagrams

The domain model has 17 entities in the package `model`. Figure 1 shows the main classes with their
most important fields and methods and the multiplicities of the JPA relationships. The complete
diagrams, with every field, are the PlantUML sources `docs/diagrams/class-diagram.puml` (domain model)
and `docs/diagrams/class-diagram-design.puml` (layers and patterns), exported as
`docs/diagrams/png/class-diagram.png` and `class-diagram-design.png`.

![Figure 1 – Domain model](../diagrams/png/domain-model-generated.png)

### Inheritance

The project uses inheritance in three places (Figures 2–4, explained in `docs/report/inheritance.md`).

![Figure 2 – Repair job hierarchy](../diagrams/png/inheritance-repair-jobs.png)

`RepairJob` is an **abstract** entity with everything a job has in common: description, estimate,
assigned mechanics, logged hours and the rules for finishing a job. `EngineJob`, `BodyworkJob` and
`ElectricalJob` add their own fields and implement the abstract method `getRequiredSpecialty()`. The
specialty rule ("an engine mechanic cannot edit a bodywork job") is written once against the abstract
class (`AccessPolicy.canWorkOn`) and works for every subclass (**polymorphism**). JPA stores the three
classes in one table with a `job_type` discriminator.

![Figure 3 – Exception hierarchy](../diagrams/png/inheritance-exceptions.png)

![Figure 4 – Interfaces and implementations](../diagrams/png/inheritance-interfaces.png)

## 5. ER diagram and schema

Hibernate creates 18 tables from the entities (17 entity tables and the join table
`repair_job_mechanics`). Figure 5 is drawn from the DDL Hibernate produces (`docs/diagrams/schema.sql`);
`docs/report/schema.md` describes every table, relationship and status column, and
`docs/report/data-structure.md` is the column-by-column data dictionary.

![Figure 5 – ER diagram (PK primary key, FK foreign key, UK unique, ? nullable)](../diagrams/png/er-diagram-generated.png)

Main points of the schema:

- **Two identifiers.** A database `id` used only for foreign keys, and a unique business `code`
  (CUS-0001, RO-1001, INV-0001…) used everywhere users see or type a record.
- **Money** is `numeric(12,2)` / `numeric(10,2)` and `BigDecimal` in Java, always 2 decimals HALF_UP.
- **Status columns** are enums stored as text; the allowed changes are coded in the enum
  (`RepairOrderStatus.canTransitionTo`), so an illegal change is refused before the entity changes.
- **Constraints the database can check** are in the database: unique plate, unique part number, one
  invoice per order (`invoices.repair_order_id` unique), one lock per record, a notification never
  stored twice. **Rules about several rows** (no overlapping appointments, stock never negative, only
  invoiced orders are paid) are checked in the services and tested.
- **Optimistic locking** (`@Version`) on spare parts, invoices, locks and the pay rule: two users
  saving the same row at the same moment get 409 instead of one change silently overwriting the other.

## 6. Architecture and object-oriented design

```
controller  →  service  →  repository  →  model (entities)
   ↑ DTO records (request / response)      ↑ enums, DomainValidation
```

- **Layers.** Controllers are thin: they turn the HTTP request into a DTO and call one service method.
  Services hold the business rules and the transactions (`@Transactional`). Repositories are Spring
  Data interfaces. Entities protect their own state.
- **Encapsulation.** Entities have no public setters for their state. They are created through
  constructors that validate every value (`DomainValidation`) and changed through methods named after the
  business action (`order.changeStatus`, `job.logWork`, `invoice.registerPayment`, `part.reserve`). Lists
  are returned as read-only views.
- **Inheritance and abstraction.** The `RepairJob` hierarchy, the abstract `WorkshopException` groups.
- **Interfaces and polymorphism.** `PaymentRule` (Strategy), `NotificationSender` (two channels),
  `UserContext` (who is the user).
- **Observer.** The repair-order module publishes `RepairOrderStatusChanged` and `RepairJobRemoving`
  events; the parts module listens and reserves, releases or returns parts. The repair orders do not
  depend on the parts module.
- **Enums with behaviour.** Status enums know their allowed transitions; `BusinessCode` formats codes;
  `PaymentRuleType` builds the matching `PaymentRule`.
- **Records.** Every DTO, the pay rules and small results (`LockStatus`, `PartLineResult`) are immutable
  Java records.
- **Testable time.** Every "now" comes from an injected `Clock`, so tests use a fixed date.

## 7. Design decisions

The detailed reasons are in `design-decisions-person-a.md` … `-d.md`. The most important ones:

| Decision | Reason |
|---|---|
| Business codes made from the database id (`BusinessCode`) | Unique without a separate counter; readable for users |
| Mechanics assigned per **job**, hours logged per job | A shared order has jobs of different specialties; pay and costs need the hours of each mechanic |
| Rules in entities and services, never in controllers | The same rule holds for the REST API, the web forms and other services |
| Role checks in the service layer (`AccessPolicy`) | Cannot be bypassed by another entry point (web page, other service) |
| Quote, invoice and payment are separate entities | Appendix E: the approved quote stays as it was; several partial payments per invoice |
| Unit price copied onto each part line | A later catalogue price change does not change old quotes or invoices |
| Estimated labour uses the highest rate of the assigned mechanics | A safe estimate, so the actual cost rarely goes above the quote |
| Over-quote: warn during the work, block at invoicing | A car cannot be left half repaired, but the customer must accept a higher bill |
| Mechanic pay on the **invoiced** labour, split by hours, cents to the mechanic with most hours | Pay follows what the customer was charged; shares always add up to the cent |
| Demo data written straight through repositories | At start-up there is no signed-in user for the role checks; entities still validate every value |
| Web sign-in keeps the username in the HTTP session and reuses `UserContext` | Same role checks for web forms and API; Spring Security can replace it later without changing services |
| Web forms follow Post/Redirect/Get | Refreshing a page never submits a form twice; the result is a green or red message |

## 8. Record locking and read-only policy

(Full section: `docs/report/locking-and-read-only.md`.)

- **Approach.** A lock is a row in `record_locks` (record type, record id, user, acquired, expires),
  not a database row lock, because a user edits over several HTTP requests. The unique constraint on
  (type, id) makes sure two users who lock at the same moment cannot both win.
- **Granularity.** One lock per order (status, jobs, mechanics) and one per job (changing, finishing a
  job), so the engine and the bodywork mechanic can work on the same order at the same time.
- **Rules.** Every edit takes or renews the lock for 15 minutes. If someone else holds an active lock
  the edit is refused with **409 Conflict** naming the holder and the expiry time. An expired lock is
  taken over. The role check runs first, so a user who may not edit can never block a record. An admin
  can force-release a lock, which is audited.
- **Read-only policy.** Reading is never blocked. Anyone who is not the holder sees the record
  read-only: the order page shows a bar "Read-only: reception1 is editing this order until 10:15", and
  `GET .../lock` returns `readOnly: true`.
- **Releasing.** The holder clicks "Finish editing" (or `DELETE .../lock`); a scheduled task deletes
  expired locks every 5 minutes.
- **Billing does not lock.** Invoicing and payments change the status through
  `RepairOrderService.transition(...)` without the lock: a payment must not fail because someone left
  an order open on screen.

## 9. Money: quotes, invoices, payments and mechanic pay

- **Rounding.** Every amount is a `BigDecimal` with 2 decimals, HALF_UP. Amounts are compared with
  `compareTo`, so 200 and 200.00 are equal. `double` is never used.
- **Quote** = Σ (estimated hours × rate) + Σ planned parts. **Actual** = Σ (logged hours × mechanic
  rate) + Σ parts used. All formulas are in one class without database access, `CostCalculator`.
- **Life cycle.** A quote is DRAFT → SENT → APPROVED / REJECTED. Sending moves the order to QUOTED,
  approving to APPROVED and reserves the planned parts. Only an order with an approved quote can be
  invoiced.
- **Over quote.** While working, the cost page shows a warning when the actual cost is above the quote.
  At invoicing, `QuoteExceededException` (422) blocks the invoice unless the customer accepted the
  difference; the acceptance is stored and audited.
- **Invoice and payments.** One invoice per completed order. Payments may be partial; the outstanding
  balance is total – paid; a payment above the balance is refused (`OverpaymentException`). When the
  invoice is paid the order is CLOSED.
- **Example (demo order RO-1002).** Labour 3 h × 45.00 + 1 h × 40.00 = 175.00; parts 107.50;
  invoice 282.50; paid 200.00; **82.50 outstanding**.
- **Mechanic pay (F7).** Only orders that are COMPLETED **and** invoiced are paid; anything else raises
  `OrderNotEligibleForPaymentException`. The configured `PaymentRule` is applied to the invoiced labour:
  `PercentageRule` (60% of 175.00 = 105.00) or `FixedFeeRule` (e.g. 50.00 per order). A negative value or
  a percentage above 100 is refused (`InvalidPaymentRuleException`). On a shared order the pay is split by
  logged hours (3 h : 1 h → 78.75 / 26.25); shares are rounded down and the leftover cents go to the
  mechanic with most hours, so they always add up exactly. Every rule change is audited.

## 10. Exception handling and validation

- **Hierarchy (Figure 3).** Every business error extends the abstract `WorkshopException`. Five groups
  map to one HTTP status each: not found 404, conflict 409, business rule 422, unauthorized 403,
  invalid request 400. A new exception only needs to extend the right group.
- **One handler, one format.** `GlobalExceptionHandler` turns every exception into the same JSON body:

```json
{ "timestamp": "2026-12-04T10:15:00", "status": 409, "error": "Conflict",
  "message": "Record RO-1001 is currently being edited by reception1. Please wait until it becomes available (lock expires at 2026-12-04T10:30)",
  "path": "/api/repair-orders/RO-1001/status" }
```

- **Validation.** Request DTOs carry Bean Validation annotations (`@NotBlank`, `@Email`, `@Positive`,
  `@Future`…). Invalid input returns 400 with a `fieldErrors` map. Entities validate again in their
  constructors, so an invalid object can never exist. The web forms run the same annotations
  (`WebForms.validate`) and show the same messages.
- **Web pages.** A business error on a form becomes a red message on the page (nothing is saved, the
  transaction rolled back); an unknown code or a missing role on a page shows an error page with the
  reason (`WebControllerAdvice`), never JSON or a stack trace.
- **Logging.** SLF4J: warnings for refused operations worth noticing, info for important changes
  (sign-in, rule changes, lock force-release), error with stack trace only in the log for unexpected
  errors. Users never see a stack trace (`server.error.include-stacktrace=never`).

## 11. Web interface

The pages are server-side Thymeleaf templates with one shared fragment (`fragments.html`) for the
logo, the navigation bar, the signed-in user and the messages. Every page can be read without
signing in except mechanic pay and the audit log.

| Page | What you can do there | Who |
|---|---|---|
| `/login` | Choose a demo user to sign in | everybody |
| `/dashboard` | Today's appointments, active orders, low stock, money still owed | everybody |
| `/customers`, `/customers/{code}` | Search; register a customer; add a vehicle; open a repair order for a vehicle | receptionist, admin |
| `/appointments` | Calendar per day and mechanic; book; confirm, complete, no-show, cancel; open an order from a booking | receptionist, admin |
| `/repair-orders`, `/repair-orders/{code}` | Open an order; lock bar; change status; add jobs; assign mechanics; log hours; add and use parts; mark jobs done; quotes; invoice; payments | each action checks its role |
| `/parts` | Add a part; receive stock; low-stock filter | parts manager, admin |
| `/invoices` | All invoices or only those still owed | everybody |
| `/mechanics` | Register a mechanic; change an hourly rate | receptionist / finance, admin |
| `/mechanic-pay` | Pay worksheet per period and mechanic; change the pay rule | finance, admin (a signed-in mechanic sees only their own pay; only finance and admin change the rule) |
| `/audit` | Audit log filtered by order, user, date and record type | finance, admin |

The REST API is documented at `/swagger-ui.html`; every operation has an `X-User-Id` field so it can be
tried as any demo user.

## 12. Testing summary

| Item | Value |
|---|---|
| Test classes | 46 |
| Test methods (`@Test` / `@ParameterizedTest`) | 289 (more test runs, because parameterized tests run once per value) |
| Unit tests (entities, services with Mockito, rules, form helpers) | 33 classes |
| Integration tests (bonus): full application with MockMvc and H2 | `BillingFlowIntegrationTest`, `RepairOrderFlowIntegrationTest`, `DemoDataIntegrationTest`, `WebPagesTest`, `WebFormsFlowTest`, `RecordLockConcurrencyTest`, `CarWorkshopApplicationTests` |
| Slice tests | `@WebMvcTest` (`CustomerControllerTest`, `DashboardControllerTest`), `@DataJpaTest` (`AuditLogServiceTest`, `DataLoaderTest`, repository tests) |
| JaCoCo line coverage, `service` package | see `target/site/jacoco/index.html` after `mvn clean test` (copy in `docs/coverage/`) – target ≥ 70% |
| Command | `mvnw clean test` on a clean clone (Windows: `.\mvnw.cmd clean test`) |

Every test follows Arrange / Act / Assert, has a name that says the behaviour
(`calculateForOrder_rejectsOrderThatIsCompletedButNotInvoiced`) and uses `assertThrows` for the
exceptions. Time is fixed with a `Clock` (1 December 2026, 09:00, Europe/Madrid).

| Area the guide requires | Normal case | Edge / error case |
|---|---|---|
| Cost calculations | `CostCalculatorTest`, `CostServiceTest` | over quote, overpayment (`InvoiceTest`, `PaymentServiceTest`) |
| Payment rules | `PercentageRuleTest` (60% of 180 = 108.00), `FixedFeeRuleTest` | negative, zero, > 100% → `InvalidPaymentRuleException`; not invoiced, in progress, no invoice, split rounding (`MechanicPayServiceTest`) |
| Appointment conflicts | `AppointmentServiceTest` | overlap, touching slots, cancelled ignored; web form shows the conflict (`WebFormsFlowTest`) |
| Record locking | `RecordLockServiceTest` | locked by another user, released, expired; 8 users locking the same order at the same moment → exactly one gets it, the others a 409 (`RecordLockConcurrencyTest`) |
| Role-based access | `AccessPolicyTest`, `RepairOrderServiceTest` | engine mechanic edits a bodywork job → 403; mechanic registers a customer on the web → refused |
| Validation and errors | `RequestValidationTest`, `GlobalExceptionHandlerTest` | 400 with `fieldErrors`; wrong number in a web form |
| Audit log | `AuditLogServiceTest` | unknown order, `from` after `to`, limit out of range, receptionist → 403 |
| Demo data | `DataLoaderTest`, `DemoDataIntegrationTest` | run twice → no duplicates; demo data off |
| Web pages and forms | `WebPagesTest`, `WebFormsFlowTest` (customer → vehicle → order → job → quote → hours → invoice → payment → CLOSED through the forms) | not signed in, wrong role, unknown code, redirect to another site refused |

## 13. Known limitations and future work

- **Login without passwords.** The web sign-in and the `X-User-Id` header trust the user's choice.
  It is enough for a demo but not for production; the next step is Spring Security with passwords,
  which only needs a new `UserContext` implementation.
- **Locks and closed browsers.** A user who closes the browser keeps the lock until it expires (at most
  15 minutes); "Finish editing" releases it at once.
- **Labour rate.** The actual cost uses the mechanic's *current* hourly rate; if finance changes it
  during an order, the actual cost of that order changes too (the invoice freezes it).
- **Mechanic pay** is calculated, not stored: there is no "paid to the mechanic" record, and a past
  period is recalculated with the rule in force now. One rule for all mechanics.
- **No VAT**; prices are final prices.
- **Embedded file database.** The data is kept in the H2 file `data/carworkshop.mv.db`, so only one
  copy of the application can use it at a time and there is no backup. A server database (PostgreSQL,
  MySQL) only needs a different `spring.datasource.url` and driver. Schema changes are applied with
  `ddl-auto=update`; a real deployment would use migrations (Flyway).
- **Notifications** are written to the console and a table; a real email/SMS channel would be one new
  `NotificationSender`.

## 14. Team contribution

See `docs/report/contribution-table.md` (who did each step) and the Git history.

## 15. AI usage log

The complete log is `docs/report/ai-usage-log.md` (Appendix B of this PDF). It is organised by the four
uses of AI that the course guidelines allow:

1. Writing one method, class or test at a time, from our own design.
2. Explaining an error message or a stack trace.
3. Suggesting test cases or edge cases we may have missed.
4. Reviewing our code for bugs, readability or security issues.

For every entry, the member recorded what they asked for, what they changed after reading the result,
and how they tested it.
