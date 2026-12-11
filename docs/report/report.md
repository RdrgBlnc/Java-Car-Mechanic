---
title: "Car Repair Workshop Management System"
subtitle: "CP2 Final Project – Team 10 – Final report"
---

# Car Repair Workshop Management System – Final report

**Team 10:** Nicolas (Person A), Laura (Person B), Rodrigo (Person C), Iciar (Person D)\
**Technology:** Java 21, Spring Boot 3.5, Maven, H2 (database file), Spring Data JPA, Thymeleaf, JUnit 5,
Mockito, JaCoCo, springdoc (Swagger UI)\
**Repository:** https://github.com/RdrgBlnc/Java-Car-Mechanic.git\
**Submission:** `Team10_FinalProject.zip` (source in `src/`, documents in `docs/`, coverage in `docs/coverage/`)

## 1. Introduction

A car repair workshop manages customers and vehicles, mechanics of several specialties, appointments,
repair orders shared by several mechanics, spare-parts stock, quotes, invoices, payments and the
mechanics' pay. On paper this leads to double bookings, lost hours, missing parts and invoices above the
approved quote.

We chose the **Car Repair Workshop** topic. It maps every concept of the main case (patients →
customers and vehicles, specialists → mechanics, cases → repair jobs, budget → quote, specialist payment
→ mechanic pay, record lock) and adds **spare-parts stock** that is reserved, used and released and can
never go negative.

The application runs with one command and no setup. It has a **REST API** under `/api` (Swagger UI),
**web pages** where each role signs in and does its daily work through forms, and **demo data**: one
user per role, John Smith with two cars, three mechanics, eleven parts and two repair orders.

## 2. Requirements summary

Full list: `docs/report/requirements.md`.

| Role | Demo user | Main responsibilities |
|----------------|----------------------|----------------------------------------------------|
| RECEPTIONIST | `reception1` | Customers, vehicles, appointments, repair orders, quotes |
| MECHANIC | `engine1`, `body1`, `electric1` | Only jobs of their own specialty: hours, parts, finishing jobs |
| PARTS_MANAGER | `parts1` | Spare-parts catalogue and stock |
| FINANCE | `finance1` | Invoices, payments, hourly rates, mechanic pay, audit log |
| ADMIN | `admin1` | Everything; force-releases locks |

Nothing can be read anonymously: every web page needs a signed-in user (otherwise the sign-in page) and
every `/api` call a known `X-User-Id` (otherwise 403). Every change checks the role in the service layer
(403 otherwise).

| ID | Feature | Summary |
|-----|--------------------|---------------------------------------------------------------------------|
| F1 | Customers and vehicles | Register, search, update; unique plate; mileage only goes up |
| F2 | Repair orders | Engine, bodywork and electrical jobs; several mechanics; OPEN → QUOTED → APPROVED → IN_PROGRESS → COMPLETED → INVOICED → CLOSED (or CANCELLED) |
| F3 | Appointments | Book, reschedule, confirm, cancel; no overlaps for a mechanic |
| F4 | Reminders | 24 h reminder and "car ready" notice, never sent twice |
| F5 | Spare parts | Stock in, low-stock warning, reserve / use / release, never negative |
| F6 | Quote vs actual | Warn above the quote during work, block at invoicing; partial payments, no overpayment |
| F7 | Mechanic pay | Percentage or fixed fee; only completed **and** invoiced orders; split by hours |
| F8 | Record locking | One editor per order or job, 15-minute timeout, read-only for others |
| F9 | Audit log | Who changed costs, quotes, rates, statuses and when; filters by order, user, date |

## 3. Use cases

![Figure 0 – Use cases (`docs/diagrams/use-case.puml`)](../diagrams/png/use-case.png){height=170mm}

## 4. UML class diagrams

The domain model has 17 entities. Figure 1 shows the main classes and relationships; the complete
diagrams are `docs/diagrams/class-diagram.puml` and `class-diagram-design.puml` (PNGs in
`docs/diagrams/png/`).

![Figure 1 – Domain model](../diagrams/png/domain-model-generated.png){height=165mm}

### Inheritance

`RepairJob` is **abstract**; `EngineJob`, `BodyworkJob` and `ElectricalJob` implement
`getRequiredSpecialty()`. The specialty rule is written once against the abstract class
(`AccessPolicy.canWorkOn`) and works for every subclass (**polymorphism**). JPA stores the three in one
table with a `job_type` column. Every business error extends the abstract `WorkshopException` (Figure 3).

<div class="figrow">
<figure><img src="../diagrams/png/inheritance-repair-jobs.png" style="width:92mm" alt=""><figcaption>Figure 2 – Repair job hierarchy</figcaption></figure>
<figure><img src="../diagrams/png/inheritance-exceptions.png" style="height:95mm" alt=""><figcaption>Figure 3 – Exception hierarchy</figcaption></figure>
</div>

![Figure 4 – Interfaces and implementations](../diagrams/png/inheritance-interfaces.png){width=100%}

## 5. ER diagram and schema

Hibernate creates 18 tables (17 entities and the join table `repair_job_mechanics`). Details:
`docs/report/schema.md` and `data-structure.md`.

![Figure 5 – ER diagram (PK primary key, FK foreign key, UK unique, ? nullable)](../diagrams/png/er-diagram-generated.png){height=175mm}

- **Two identifiers:** a database `id` for foreign keys and a unique business `code` (CUS-0001,
  RO-1001) that users see.
- **Money** is `numeric(12,2)` and `BigDecimal`, 2 decimals, HALF_UP.
- **Statuses** are enums; allowed changes are coded in the enum (`canTransitionTo`).
- **Database constraints:** unique plate, unique part number, one invoice per order, one lock per
  record. **Rules across rows** (no overlaps, no negative stock, only invoiced orders paid) are in the
  services and tested.
- **`@Version`** on parts, invoices, locks and the pay rule: two users saving at once get a 409.

## 6. Architecture and object-oriented design

`controller → service → repository → model`, with DTO records for requests and responses.

- **Layers.** Thin controllers; rules and transactions in services; Spring Data repositories.
- **Encapsulation.** No public setters; constructors validate every value; changes go through business
  methods (`order.changeStatus`, `part.reserve`).
- **Interfaces and polymorphism.** `PaymentRule` (Strategy), `NotificationSender`, `UserContext`.
- **Observer.** Repair orders publish events; the parts module listens, so orders do not depend on it.
- **Enums and records.** Status enums know their transitions; all DTOs are immutable records.
- **Testable time.** "Now" comes from an injected `Clock`.

## 7. Design decisions

Full reasons: `design-decisions-person-a.md` to `-d.md`.

| Decision | Reason |
|---------------------------------------------|-------------------------------------------------------|
| Role checks in the service layer (`AccessPolicy`) | Cannot be bypassed from the web pages or the API |
| Mechanics assigned and hours logged per **job** | Shared orders mix specialties; pay needs each mechanic's hours |
| Quote, invoice and payment are separate entities | The approved quote never changes; several partial payments |
| Unit price copied onto each part line | Later price changes do not alter old quotes or invoices |
| Over quote: warn during work, block at invoicing | Work can finish; the customer must accept a higher bill |
| Pay on the **invoiced** labour, leftover cents to the mechanic with most hours | Pay follows what was charged; shares add up exactly |
| Web sign-in reuses `UserContext` | Same role checks for forms and API; Spring Security can replace it later |
| Forms use Post/Redirect/Get | Refreshing never submits twice |

## 8. Record locking and read-only policy

- **Approach.** A lock is a row in `record_locks`, because a user edits over several requests. The
  unique constraint on (type, id) means two users locking at once cannot both win (tested with 8
  concurrent users).
- **Granularity.** One lock per order and one per job, so two mechanics can work on one order.
- **Rules.** Every edit takes or renews the lock for 15 minutes. Another user's edit gets **409** with
  the holder and expiry time. Expired locks are taken over; an admin can force-release (audited).
- **Read-only.** Reading is never blocked; others see "Read-only: reception1 is editing this order".
- **Release.** "Finish editing", or a scheduled task deletes expired locks every 5 minutes. Billing
  does not take the lock, so a payment never fails because an order is open on screen.

## 9. Money: quotes, invoices, payments and mechanic pay

- **Rounding.** `BigDecimal`, 2 decimals, HALF_UP, compared with `compareTo`; never `double`.
- **Formulas** (in `CostCalculator`): quote = estimated hours × rate + planned parts; actual = logged
  hours × rate + parts used.
- **Quote** DRAFT → SENT → APPROVED / REJECTED; approval reserves the parts. Only orders with an
  approved quote are invoiced; above the quote, `QuoteExceededException` (422) unless the customer
  accepted.
- **Payments** may be partial; overpayment is refused; a paid invoice closes the order.
- **Example RO-1002:** labour 175.00 + parts 107.50 = 282.50; paid 200.00; **82.50 outstanding**.
- **Mechanic pay:** only COMPLETED **and** invoiced orders (`OrderNotEligibleForPaymentException`
  otherwise). 60% of 175.00 = 105.00, split 3 h : 1 h → 78.75 / 26.25. Rule changes are audited.

## 10. Exception handling and validation

- **Hierarchy (Figure 3).** Five groups under `WorkshopException`, one HTTP status each: 404, 409, 422,
  403, 400.
- **One handler.** `GlobalExceptionHandler` returns the same JSON body (`status`, `error`, `message`,
  `path`) for every error, never a stack trace.
- **Validation.** Bean Validation on request DTOs (400 with `fieldErrors`); entities validate again in
  their constructors; the web forms use the same annotations.
- **Web pages.** Errors show as a red message or an error page, never JSON.

## 11. Web interface

Thymeleaf pages share one fragment for the logo, navigation, signed-in user and messages.

| Page | What you can do | Who |
|-------------------------|--------------------------------------------------|-------------------------|
| `/login`, `/dashboard` | Sign in; today's appointments, active orders, low stock, money owed | any signed-in user |
| `/customers`, `/appointments` | Register customers and vehicles; book and manage appointments | receptionist, admin |
| `/repair-orders` | Lock, status, jobs, mechanics, hours, parts, quotes, invoice, payments | per action |
| `/parts` | Add parts, receive stock, low-stock filter | parts manager, admin |
| `/invoices`, `/mechanics` | Invoices owed; register mechanics, change rates | any signed-in user / finance, admin |
| `/mechanic-pay`, `/audit` | Pay worksheet and rule; audit log | finance, admin |

## 12. Testing summary

**48 test classes, 295 test methods (327 test runs, counting each case of the parameterized tests)**,
run with `mvnw clean test`. Tests follow Arrange / Act / Assert,
name the behaviour (`calculateForOrder_rejectsOrderThatIsCompletedButNotInvoiced`) and use
`assertThrows`. Unit tests use Mockito; integration tests (bonus) start the whole app with MockMvc and
H2. JaCoCo report: `docs/coverage/index.html`.

| Check | Result |
|---------------------------------------------|---------------------------------------------------|
| `mvnw clean package` on a fresh clone (11 Dec 2026, macOS, Java 21.0.13) | Build succeeded: 327 tests run, 0 failures, 0 errors, 0 skipped |
| JaCoCo line coverage, `service` package (target ≥ 70%) | **93.8%** (82.9% of branches); `service.pricing` 100%, `service.notification` 94.2% |
| JaCoCo line coverage, whole project | 91.3% (77.4% of branches) |
| JAR copied to another folder and started with `java -jar` | Started in about 2 s with the demo data; without a user, pages go to the sign-in page and `/api` answers 403; signed in, pages, REST API and Swagger UI answered |

| Area | Tests | Edge / error cases |
|------------------|----------------------------------------|------------------------------------------|
| Costs and payments | `CostCalculatorTest`, `InvoiceTest`, `PaymentServiceTest` | over quote, overpayment |
| Pay rules | `PercentageRuleTest`, `MechanicPayServiceTest` | negative, > 100%, not invoiced, split rounding |
| Appointments | `AppointmentServiceTest` | overlap, touching slots, cancelled ignored |
| Record locking | `RecordLockServiceTest`, `RecordLockConcurrencyTest` | other holder, expired; 8 users at once → one wins |
| Roles and sign-in | `AccessPolicyTest`, `RepairOrderServiceTest`, `ApiSignInIntegrationTest`, `ApiSignInInterceptorTest` | engine mechanic on a bodywork job → 403; every `/api` read without a user → 403 |
| Validation | `RequestValidationTest`, `GlobalExceptionHandlerTest` | 400 with `fieldErrors` |
| Web | `WebPagesTest`, `WebFormsFlowTest` | full order through the forms; not signed in → sign-in page; wrong role; unknown code |

## 13. Known limitations and future work

- **No passwords.** Sign-in and the `X-User-Id` header trust the user: anyone who knows a username can act
  as that user. Next step: Spring Security with BCrypt-hashed passwords.
- **Locks** stay up to 15 minutes if a browser is closed without "Finish editing".
- **Mechanic pay** is calculated, not stored, with one rule for all mechanics. **No VAT.**
- **H2 file database:** one app instance, no backups, `ddl-auto=update` instead of migrations.
- **Notifications** go to the console and a table, not email or SMS.

## 14. Team contribution and AI usage

The contribution table is Appendix A. The AI usage log (Appendix B) is grouped by the four allowed uses
of AI: writing code from our own design, explaining errors, suggesting test cases and reviewing code.
