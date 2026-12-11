# Car Repair Workshop Management System

<img src="src/main/resources/static/images/logo.svg" alt="Logo" width="72">

Final project (CP2), Team 10. Spring Boot 3 + Java 21 + Maven + H2 + Thymeleaf.

Git repository: https://github.com/RdrgBlnc/Java-Car-Mechanic.git

Submitted as `Team10_FinalProject.zip`. Where to find each part in this folder:

| What | Where |
|---|---|
| Final report (PDF), with the AI usage log and contribution table as appendices | `docs/report/Team10_Report.pdf` |
| User guide (PDF): how each role signs in and what they can do | `docs/user-guide/Team10_UserGuide.pdf` |
| Running instructions | `docs/Team10_RunningInstructions.txt` |
| JaCoCo coverage report | `docs/coverage/index.html` |
| Diagrams (use case, class, ER, inheritance) | `docs/diagrams/png/` (sources in `docs/diagrams/`) |
| Source code and tests | `src/main/java`, `src/test/java` |

## Requirements

- Java 21 (JDK)
- Maven 3.9+, or the Maven wrapper included in the project (`mvnw` / `mvnw.cmd`)

No database setup is needed: the app uses an H2 database stored in the file `data/carworkshop.mv.db`
(created next to where you start it). Data you create is kept between runs; the demo data is loaded only
the first time. To start again from scratch, stop the app and delete the `data` folder.
The tests always use a separate in-memory database (`src/test/resources/config/application.properties`).

## Build and run

```bash
./mvnw clean package       # Windows: .\mvnw.cmd clean package  (compiles, runs all tests, builds the JAR)
java -jar target/Team10_CarWorkshop.jar
```

Or during development: `./mvnw spring-boot:run`

Then open:

- Web pages: http://localhost:8080 (dashboard; you are sent to the sign-in page first). **Sign in** at http://localhost:8080/login with one of the
  demo users (no password): `reception1`, `engine1`, `body1`, `electric1`, `parts1`, `finance1`, `admin1`.
- Pages: `/customers`, `/customers/{code}`, `/appointments`, `/repair-orders`, `/repair-orders/{code}`,
  `/parts`, `/invoices`, `/mechanics`, `/mechanic-pay`, `/audit`. Each page has forms for the work of
  the signed-in role (register customers and vehicles, book appointments, open orders, add jobs, log hours,
  use parts, quotes, invoices, payments, pay rule); every form goes through the same service as the API.
- Swagger UI (REST API, try it with the `X-User-Id` field): http://localhost:8080/swagger-ui.html
- API: http://localhost:8080/api/customers, with the header `X-User-Id: reception1` for changes
- H2 console: off by default, because it gives full access to the database. To look at the tables while developing,
  start with `--spring.h2.console.enabled=true` and open http://localhost:8080/h2-console
  (JDBC URL `jdbc:h2:file:./data/carworkshop`, user `sa`, no password)

Running instructions for the grader: [`docs/Team10_RunningInstructions.txt`](docs/Team10_RunningInstructions.txt).
User guide (all roles): [`docs/user-guide/user-guide.md`](docs/user-guide/user-guide.md).

## Demo data

Loaded at start-up by `config/DataLoader` (invented data only):

| What | Demo data |
|---|---|
| Users (one per role) | `admin1` ADMIN, `reception1` RECEPTIONIST, `finance1` FINANCE, `parts1` PARTS_MANAGER, `engine1` / `body1` / `electric1` MECHANIC |
| Customers | John Smith (CUS-0001) with a Seat Leon (VEH-0001, 1234ABC) and a Toyota Corolla (VEH-0002, 5678DEF); Mary Jones (CUS-0002) with a Renault Clio |
| Mechanics | MEC-001 Michael Brown (ENGINE, 45.00/h, `engine1`), MEC-002 Sara Lopez (BODYWORK, 40.00/h, `body1`), MEC-003 Ivan Ruiz (ELECTRICAL, 42.00/h, `electric1`) |
| Spare parts | 11 parts (PRT-0001...); timing belt kit and H7 bulb are below their reorder level |
| Appointments | Today 09:00 John / MEC-001 and 11:30 Mary / MEC-003 (confirmed), tomorrow 10:00 John / MEC-002 (pending: gets a reminder) |
| RO-1001 | John's Seat, **IN_PROGRESS**: engine job (brakes, MEC-001) + bodywork job (rear bumper, MEC-002), quote QUO-0001 approved (332.50), parts reserved, 1.5 h logged |
| RO-1002 | John's Toyota, **INVOICED**: engine 3 h + bodywork 1 h = 175.00 labour + 107.50 parts = 282.50 (INV-0001), 200.00 paid, **82.50 outstanding**; mechanic pay 60% = 105.00 → 78.75 / 26.25 |

Start without it (users only) to follow `docs/requests/*.http` from CUS-0001:
`java -jar target/Team10_CarWorkshop.jar --workshop.demo-data=false`.

## Tests and coverage

```bash
./mvnw clean test          # Windows: .\mvnw.cmd clean test
```

The JaCoCo coverage report is generated at `target/site/jacoco/index.html`; the submitted copy is
`docs/coverage/index.html`.
Target: at least 70% line coverage on the `service` package.

## Project structure

```
src/main/java/com/carworkshop/
├── controller/    REST controllers (thin: no business rules) and the web page controllers
│                  (WebPageController, WebActionController, WebLoginController, WebControllerAdvice)
├── service/       business rules (unit tested); pricing/ (payment rules), event/, notification/
├── repository/    Spring Data JPA repositories
├── model/         entities (+ enums/)
├── dto/           request/response objects (records)
├── exception/     WorkshopException hierarchy + GlobalExceptionHandler
├── config/        Clock, scheduling, DataLoader (demo data), OpenApiConfig (Swagger)
└── security/      UserContext (X-User-Id header or web sign-in) and AccessPolicy (roles, specialty)
src/main/resources/
├── templates/     Thymeleaf pages (fragments.html: logo, navigation bar, messages)
└── static/        css/dashboard.css, images/logo.svg
docs/
├── report/        report.md (final report), requirements, schema, data-structure, inheritance,
│                  design decisions, locking, AI usage log, contribution table
├── diagrams/      PlantUML sources (use case, class, ER, inheritance), schema.sql, png/ exports
├── user-guide/    user-guide.md (all roles) + detailed API guides per role
├── requests/      IntelliJ HTTP request files
├── coverage/      JaCoCo coverage report (open index.html)
└── Team10_RunningInstructions.txt
```

## API implemented so far (Person A)

Every page needs a signed-in user (otherwise you are sent to `/login`) and every `/api` call, reads included,
needs the `X-User-Id` header with a known user (otherwise 403). Changes need the `X-User-Id` header with a
RECEPTIONIST or ADMIN user (the hourly rate: FINANCE or ADMIN; completing an appointment: also MECHANIC),
otherwise 403.

The web login stores the selected demo user in the session. For the REST API, `X-User-Id` is a demo
stand-in for real authentication, not a secure identity mechanism: a caller who knows a username can
impersonate it. Full Spring Security with password hashing is future work.

| Method | URL | What it does |
|---|---|---|
| POST | `/api/customers` | Register a customer (gets CUS-0001...) |
| GET | `/api/customers?search=smith` | Search by code, name, email or phone (no search = all) |
| GET | `/api/customers/{code}` | View a customer and their vehicles |
| PUT | `/api/customers/{code}` | Update a customer (changes are audited) |
| POST | `/api/customers/{code}/vehicles` | Register a vehicle for a customer (gets VEH-0001...) |
| GET | `/api/customers/{code}/vehicles` | List a customer's vehicles |
| GET | `/api/vehicles/{code}` | View a vehicle |
| GET | `/api/vehicles?plate=1234-ABC` | Find a vehicle by licence plate |
| PUT | `/api/vehicles/{code}` | Update a vehicle (mileage can only go up) |
| POST | `/api/mechanics` | Register a mechanic (gets MEC-001...) |
| GET | `/api/mechanics?specialty=ENGINE` | List active mechanics |
| GET | `/api/mechanics/{code}` | View a mechanic |
| PATCH | `/api/mechanics/{code}/hourly-rate` | Change the hourly rate (audited) |
| POST | `/api/mechanics/{code}/deactivate` | Deactivate a mechanic |
| POST | `/api/appointments` | Book an appointment (rejects overlaps for the same mechanic) |
| GET | `/api/appointments?date=2026-12-02&mechanic=MEC-001` | One day's appointments (today if no date) |
| GET | `/api/appointments?customer=CUS-0001` | A customer's appointments |
| GET | `/api/appointments/{code}` | View an appointment |
| PUT | `/api/appointments/{code}/reschedule` | Move an appointment (goes back to PENDING) |
| POST | `/api/appointments/{code}/confirm` | PENDING → CONFIRMED |
| POST | `/api/appointments/{code}/cancel` | → CANCELLED |
| POST | `/api/appointments/{code}/complete` | CONFIRMED → COMPLETED (only once it has started) |
| POST | `/api/appointments/{code}/missed` | → MISSED (only once it has started) |

Ready-made requests for IntelliJ's HTTP client: `docs/requests/person-a.http`.

## API implemented so far (Person B)

Changes need the `X-User-Id` header with an existing user (see "Current user" below).

| Method | URL | What it does |
|---|---|---|
| POST | `/api/repair-orders` | Open a repair order for a vehicle (gets RO-1001...); one active order per vehicle |
| GET | `/api/repair-orders?vehicle=&customer=&mechanic=&status=` | Find orders (no filter = active orders) |
| GET | `/api/repair-orders/{code}` | View an order with its jobs, mechanics and hours |
| PATCH | `/api/repair-orders/{code}/status` | Change status (`{"status": "QUOTED"}`...); COMPLETED sends a "car ready" notice |
| POST | `/api/repair-orders/{code}/jobs` | Add an ENGINE, BODYWORK or ELECTRICAL job |
| DELETE | `/api/repair-orders/{code}/jobs/{id}` | Remove a job added by mistake (only while nothing is recorded on it) |
| PUT | `/api/repair-orders/{code}/jobs/{id}` | Change a job's description / estimate |
| POST | `/api/repair-orders/{code}/jobs/{id}/mechanics` | Assign a mechanic (same specialty as the job) |
| DELETE | `/api/repair-orders/{code}/jobs/{id}/mechanics/{mechanicCode}` | Unassign a mechanic (only without logged hours) |
| POST | `/api/repair-orders/{code}/jobs/{id}/work-logs` | The current mechanic logs hours (own specialty only) |
| GET | `/api/repair-orders/{code}/work-logs` | All hours logged on an order |
| POST | `/api/repair-orders/{code}/jobs/{id}/complete` / `reopen` | Finish / re-open a job |
| GET / POST / DELETE | `/api/repair-orders/{code}/lock` | See / take / release the 15-minute edit lock of the order |
| GET / POST / DELETE | `/api/repair-orders/{code}/jobs/{id}/lock` | Same for one job |
| PUT | `/api/mechanics/{code}/user` | ADMIN links a mechanic to their user (`{"username": "engine1"}`) |
| GET | `/api/notifications?reference=RO-1001` / `?type=CAR_READY` | Notification history |
| POST | `/api/notifications/appointment-reminders` | Send the reminders for the next 24 hours now |

Ready-made requests: `docs/requests/person-b.http` (run requests 1-3 of `person-a.http` first).
Errors: 403 = role or specialty not allowed, 409 = someone else is editing (read-only).

Every error returns the same JSON body:

```json
{ "timestamp": "...", "status": 404, "error": "Not Found",
  "message": "Customer not found: CUS-9999", "path": "/api/customers/CUS-9999" }
```

Validation errors also include `"fieldErrors": { "email": "Email is not valid" }`.

## API implemented so far (Person C)

| Method | URL | What it does |
|---|---|---|
| POST | `/api/parts` | Add a spare part to the catalogue (gets PRT-0001...) — PARTS_MANAGER, ADMIN |
| GET | `/api/parts?search=brake` / `?lowStock=true` | Find parts / parts to reorder |
| GET | `/api/parts/{code}` | Stock, reserved and available quantities |
| PUT | `/api/parts/{code}` | Change name, price, reorder level (audited) |
| POST | `/api/parts/{code}/stock` | Goods received: `{"quantity": 10}` |
| POST | `/api/parts/{code}/deactivate` | Remove a part from the catalogue |
| POST | `/api/repair-orders/{code}/jobs/{id}/parts` | Put a part on a job: PLANNED (OPEN/QUOTED), RESERVED (APPROVED) or CONSUMED (IN_PROGRESS) |
| POST | `/api/repair-orders/{code}/jobs/{id}/parts/{lineId}/consume` | Use a planned/reserved part during the work |
| DELETE | `/api/repair-orders/{code}/jobs/{id}/parts/{lineId}` | Release a part that is not needed |
| GET | `/api/repair-orders/{code}/parts` | All part lines of an order |
| GET | `/api/repair-orders/{code}/costs` | Estimate vs approved quote vs actual vs invoiced vs paid, with an over-quote warning |
| POST / GET | `/api/repair-orders/{code}/quotes` | Make a quote (DRAFT, QUO-0001) / list the order's quotes |
| GET | `/api/quotes/{code}` | View a quote |
| POST | `/api/quotes/{code}/recalculate` / `send` / `approve` / `reject` | Quote life cycle; send → order QUOTED, approve → order APPROVED and parts reserved |
| POST / GET | `/api/repair-orders/{code}/invoice` | Invoice a COMPLETED order (INV-0001, FINANCE/ADMIN; `{"acceptOverQuote": true}` above the quote) |
| GET | `/api/invoices` / `?outstanding=true` / `/api/invoices/{code}` | Invoices, unpaid invoices, one invoice with its payments |
| POST / GET | `/api/invoices/{code}/payments` | Record a payment (PAY-0001) / list payments; fully paid → order CLOSED |
| GET | `/dashboard` | Thymeleaf dashboard: customers, today's appointments, active orders, low stock, outstanding payments |

Ready-made requests: `docs/requests/person-c.http`. Errors: 422 = not enough stock, cost above the quote,
overpayment; 409 = second invoice, or two users changing the same part/invoice at once.

## API implemented so far (Person D)

| Method | URL | What it does |
|---|---|---|
| GET | `/api/mechanic-pay/rule` | The mechanic payment rule in use (default: 60% of the invoiced labour) |
| PUT | `/api/mechanic-pay/rule` | Change it: `{"type": "PERCENTAGE", "value": 60}` or `{"type": "FIXED_FEE", "value": 50}` — FINANCE, ADMIN (audited) |
| GET | `/api/repair-orders/{code}/mechanic-pay` | Pay for one completed **and** invoiced order, split by hours — FINANCE, ADMIN |
| GET | `/api/mechanic-pay?from=&to=&mechanic=` | Pay worksheet for a period with totals per mechanic; a MECHANIC only sees their own |
| GET | `/api/audit?order=&user=&from=&to=&entityType=&entityId=&limit=` | Audit log, newest first; filters are optional and combined — FINANCE, ADMIN |
| GET | `/api/repair-orders/{code}/audit` | Whole history of one order: the order, its jobs, quotes, invoice, payments and locks |

Ready-made requests: `docs/requests/person-d.http` (run `person-c.http` first). Errors: 400 = invalid rule
(negative, zero, above 100%) or `from` after `to`, 422 = order not completed and invoiced.

## Web pages and forms

| Method | URL | What it does |
|---|---|---|
| GET / POST | `/login`, `/logout` | Sign in as a demo user (kept in the HTTP session) / sign out |
| GET | `/dashboard`, `/customers`, `/appointments`, `/repair-orders`, `/parts`, `/invoices`, `/mechanics` | Pages; signed-in users only |
| GET | `/mechanic-pay`, `/audit` | Pay worksheet and audit log — FINANCE, ADMIN (a mechanic sees their own pay) |
| POST | `/customers`, `/customers/{code}/vehicles` | Register a customer / a vehicle |
| POST | `/appointments`, `/appointments/{code}/{confirm,complete,missed,cancel}` | Book / change an appointment |
| POST | `/mechanics`, `/mechanics/{code}/rate` | Register a mechanic / change the hourly rate |
| POST | `/repair-orders`, `/repair-orders/{code}/{status,lock,unlock,jobs,quotes,invoice,payments}` | Order actions |
| POST | `/repair-orders/{code}/jobs/{id}/{mechanics,hours,parts,complete,unlock}` | Job actions |
| POST | `/repair-orders/{code}/quotes/{quote}/{send,approve,reject}` | Quote actions |
| POST | `/parts`, `/parts/{code}/stock` | Add a part / receive stock |
| POST | `/mechanic-pay/rule` | Change the mechanic-pay rule |

Every form answers with a redirect (Post/Redirect/Get) and a green, amber or red message. The
signed-in user is read by `HeaderUserContext` from the session when there is no `X-User-Id` header,
so the services check roles, locks and rules exactly as for the API.

## For teammates: what Person A's code gives you

- **Enums** (`model/enums`): `UserRole`, `Specialty`, `RepairOrderStatus` (with `canTransitionTo`),
  `AppointmentStatus`, `AppointmentType`, `QuoteStatus`, `PaymentStatus`, `AuditAction`.
- **Exceptions** (`exception`): throw the specific ones from your services; the handler already maps them.
  Need a new one? Extend the right group (`ResourceNotFoundException` → 404, `ConflictException` → 409,
  `BusinessRuleException` → 422, `InvalidRequestException` → 400) and it is handled automatically.
- **`BusinessCode`** (`model`): `BusinessCode.REPAIR_ORDER.format(id)` → `RO-1001`. Also SPARE_PART, QUOTE, INVOICE, PAYMENT.
  Pattern: save the entity, then `saved.assignCode(BusinessCode.X.format(saved.getId()))`.
- **`DomainValidation`** (`model`): `requireText`, `requirePositiveAmount` (BigDecimal, 2 decimals), `requireBetween`...
  Use them in your entity constructors.
- **`AuditService`**: call `recordFieldChange(...)`, `recordStatusChange(...)` or `recordCreation(...)`
  whenever a cost, quote, rate or approval changes.
- **Loading entities**: `customerService.getCustomer(code)`, `vehicleService.getVehicle(code)`,
  `mechanicService.getMechanic(code)` never return null; they throw a NotFound exception.
- **`TestData`** (`src/test/.../testdata`): `TestData.customer()`, `vehicle(owner)`, `mechanic(Specialty)`,
  `fixedClock()`, `withId(entity, id)`, `saveWithId(id)` for mocked `save()`. Add your own builders there.
- **Time**: inject `java.time.Clock` instead of calling `LocalDateTime.now()` so tests can fix the time.
- **Current user**: inject `UserContext` (`security`) and call `currentUsername()`; it reads the
  `X-User-Id` header for now, so do not read the header yourself.

## For teammates: what Person B's code gives you

- **Permissions** (`security/AccessPolicy`): `requireAnyRole(UserRole.FINANCE, ...)` returns the current
  `AppUser` or throws 403; `requireCurrentMechanic()`, `requireCanWorkOn(job)` for the specialty rule.
- **Demo users**: `admin1`, `reception1`, `finance1`, `parts1`, `engine1`, `body1`, `electric1` are created
  at start-up by `config/DataLoader` (`workshop.seed-users=true`); the demo mechanics are already linked.
  Other mechanics are linked to their user with `PUT /api/mechanics/{code}/user`.
- **Repair orders**: `repairOrderService.getOrder(code)`; to change the status from another service
  (e.g. INVOICED, CLOSED) call `repairOrderService.transition(order, target, username)`.
- **Hours and costs**: `WorkLog.getLabourCost()` (hours × rate), `RepairJob.getTotalHours()`,
  `RepairOrder.getHoursByMechanic()` (pay split), `RepairOrder.getCompletedAt()`.
- **Locks** (`RecordLockService`): `acquireFor(type, id, username)` before editing any record,
  `requireNotLockedByOthers(...)` for append-only changes; 409 is handled for you.
- **Notifications**: implement `NotificationSender` to add a channel; `NotificationService.notifyCarReady(order)`.
- **TestData**: `repairOrder(vehicle)`, `startWork(order)`, `engineJob()` / `bodyworkJob()` / `electricalJob()`,
  `addJob(order, job, id)`, `logHours(job, mechanic, "2.5")`, `lock(...)`; `MutableClock` to move time forward.

## For teammates: what Person C's code gives you

- **Invoices for mechanic pay (D3)**: `invoiceService.getInvoiceForOrder(code)`; an order is invoiced when its
  status is INVOICED or CLOSED. The invoice keeps the actual labour (`getLabourAmount()`) and parts separately.
- **Costs** (`CostCalculator`): `actualLabour(order)`, `actualParts(usages)`, `estimatedLabour(order)`; all
  BigDecimal with 2 decimals. `CostService.summarize(order)` gives the whole estimate-vs-actual picture.
- **Audit (D4)**: quotes (`Quote`), invoices (`Invoice`), payments (`Payment`), parts (`SparePart`) and part
  lines (on `RepairJob`) are all in the audit log.
- **Demo data (D5)**: create parts with `new SparePart(partNumber, name, price, stock, reorderLevel)` and
  `assignCode(BusinessCode.SPARE_PART.format(id))`; quotes and invoices are best created through the services.
- **Events**: `RepairOrderStatusChanged` / `RepairJobRemoving` (`service/event`) to react to repair orders.
- **TestData**: `sparePart()`, `partUsage(...)`, `quote(...)`, `approvedQuote(...)`, `invoice(...)`;
  `TestAccess` gives a real `AccessPolicy` with `actAs("finance1", UserRole.FINANCE)`.

## Team 10

| Member | Area |
|---|---|
| Nicolas | Foundation, customers & vehicles, appointments, audit service |
| Laura | Repair orders, roles, locking, reminders |
| Rodrigo | Spare parts, quotes, invoices, payments |
| Iciar | Mechanic pay, integration, QA, documentation |
