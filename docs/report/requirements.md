# Report section: Requirements summary

## 1. The problem

A car repair workshop needs one system for its customers and their vehicles, the mechanics of several
specialties, appointments, repair orders shared by several mechanics, spare-parts stock, quotes against
final invoices, payments and mechanic pay.

We chose the **Car Repair Workshop** topic from the list of alternatives in the project guide. It has the
same difficulty as the main case; this table shows how the required concepts map:

| Main case (medical center) | Our system (car workshop) |
|---|---|
| Patient (PAT-0001) | Customer (CUS-0001) with one or more vehicles (VEH-0001) |
| Specialist, specialties (dentistry, podiatry) | Mechanic (MEC-001), specialties ENGINE, BODYWORK, ELECTRICAL |
| Case of one specialty, specialty-specific record | Repair job of one specialty: `EngineJob`, `BodyworkJob`, `ElectricalJob` |
| Shared patient record | Repair order (RO-1001) shared by several mechanics |
| Budget / approved budget | Quote (QUO-0001) approved by the customer |
| Actual cost | Hours × mechanic rate + spare parts used |
| Invoice, payment, outstanding balance | Invoice (INV-0001), payment (PAY-0001), outstanding balance |
| Specialist payment | Mechanic pay (percentage or fixed fee, split by hours) |
| Patient record lock | Repair order / job lock with a 15-minute timeout |

Extra difficulty from the topic: **spare-parts stock** (reserve, use, release, never negative).

## 2. Users and roles

| Role | Demo user | Main responsibilities |
|---|---|---|
| RECEPTIONIST (service advisor) | `reception1` | Registers customers and vehicles, books appointments, opens repair orders, makes and sends quotes, records the customer's approval |
| MECHANIC | `engine1`, `body1`, `electric1` | Works only on jobs of their own specialty: adds/finishes jobs, logs hours, uses parts |
| PARTS_MANAGER | `parts1` | Maintains the spare-parts catalogue and stock |
| FINANCE | `finance1` | Reviews costs, issues invoices, records payments, changes hourly rates, configures payment rules, calculates mechanic pay |
| ADMIN | `admin1` | Manages users and roles, links mechanics to users, can force-release locks, reads the audit log |

Every user must sign in (web) or send `X-User-Id` (API) to read; every change checks the role in the service layer (`AccessPolicy`) and returns 403 otherwise.

## 3. Functional requirements

| ID | Feature | What the system must do | Owner |
|---|---|---|---|
| F1 | Customers and vehicles | Register, search, view and update customers (CUS-0001) and their vehicles (VEH-0001); unique licence plate; mileage can only go up | A |
| F2 | Repair orders | Open an order for a vehicle (RO-1001), add engine / bodywork / electrical jobs with type-specific fields, assign several mechanics, log hours; order life cycle OPEN → QUOTED → APPROVED → IN_PROGRESS → COMPLETED → INVOICED → CLOSED (or CANCELLED) | B |
| F3 | Appointments | Create, reschedule, cancel; status PENDING, CONFIRMED, COMPLETED, CANCELLED, MISSED; reject overlapping appointments of the same mechanic | A |
| F4 | Reminders | Mock notification service: appointment reminder 24 h before and "car ready" notice; logged to the console and a table; never sent twice | B |
| F5 | Spare-parts stock | Catalogue (PRT-0001), add stock, low-stock warning, reserve / consume / release parts on jobs, never negative stock | C |
| F6 | Quote vs actual cost | Quote = labour estimate + parts estimate; actual = hours × rate + parts used; warn while working, block at invoicing above the approved quote; invoice, payments, outstanding balance, no overpayment | C |
| F7 | Mechanic pay | Configurable rule (`PercentageRule`, `FixedFeeRule`), only for orders that are completed **and** invoiced, split by logged hours when several mechanics share an order; rule changes audited | D |
| F8 | Record locking | Only one user edits an order or job at a time; 15-minute timeout for abandoned locks; others get read-only access | B |
| F9 | Audit log | Who changed which cost, quote, rate, status or approval, and when; viewable by order, user or date | A (writing), D (view) |
| Bonus | Dashboard, Swagger, Spring Security, integration tests | Thymeleaf dashboard (Appendix H), API docs, login with roles | C, D |

## 4. Business rules (the hard parts)

- **No double booking**: two appointments of the same mechanic may not overlap; touching slots are allowed and cancelled ones are ignored.
- **Specialty rule**: a mechanic can only work on jobs of their own specialty (an engine mechanic cannot edit a bodywork job).
- **Locking**: a lock lasts 15 minutes without activity; another user gets 409 and can still read; an expired lock is taken over safely inside a transaction.
- **Money**: every amount is a `BigDecimal` with 2 decimals (HALF_UP); quote, invoice, payment and outstanding balance are separate records (Appendix E).
- **Over quote**: the actual cost may pass the approved quote during the work (warning), but the invoice is blocked unless the customer accepted the difference.
- **Stock**: a part can only be reserved or used if it is available; releasing returns it.
- **Mechanic pay**: only completed and invoiced orders are eligible; the amount is split by each mechanic's share of the logged hours; invalid rules (negative, above 100%) are rejected.

## 5. Non-functional requirements

| Area | Requirement | How we meet it |
|---|---|---|
| Platform | Java 21, Maven, Spring Boot 3 | `pom.xml` (Spring Boot 3.5) |
| Setup | Runs with no installation besides Java | In-memory H2, demo data loaded at start-up |
| Architecture | Thin controllers, rules in services | `controller` → `service` → `repository` → `model` packages |
| Errors | Own exception hierarchy, one handler, same JSON body, no stack traces | `WorkshopException`, `GlobalExceptionHandler`, `ErrorResponse` |
| Validation | Bean Validation on every request | `@Valid` request records, `fieldErrors` in the response |
| Testing | 25+ unit tests, JaCoCo ≥ 70% on `service`, `mvn test` green on a fresh copy of the project | JUnit 5, Mockito, AssertJ, JaCoCo plugin |
| Security | Role checks in the service layer, no secrets in code, no SQL by string concatenation | `AccessPolicy`, Spring Data JPA |
| Time | Testable business logic | `Clock` injected everywhere |
| Data | Invented sample data only | `DataLoader` |

## 6. Use cases

The diagram is in `docs/diagrams/use-case.puml`.

| Actor | Use cases |
|---|---|
| Receptionist | Register / search / update customer; register vehicle; book / reschedule / cancel appointment; open repair order; make and send a quote; record quote approval or rejection; send reminders now; record a payment |
| Mechanic | View own work; add / change / finish / re-open a job of own specialty; log hours; use spare parts; take / release the edit lock |
| Parts manager | Add part to catalogue; receive stock; change price or reorder level; see low-stock parts |
| Finance | View costs (estimate vs actual); issue invoice; record payment; change hourly rate; configure payment rule; calculate mechanic pay |
| Admin | Link mechanic to user; force-release a lock; view audit log; everything an explicit permission allows |
| System (scheduler) | Send appointment reminders; clean up expired locks; send "car ready" notice when an order is completed |
