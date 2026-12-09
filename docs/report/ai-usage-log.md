# AI usage log (team)

The log is organised by the four ways the course guidelines allow us to use AI:

1. **Writing one method, class or test at a time, from our own design**
2. **Explaining an error message or a stack trace**
3. **Suggesting test cases or edge cases we may have missed**
4. **Reviewing our code for bugs, readability or security issues**

Every member adds one row **while working**, in the section that matches what they asked the AI to do.
The last two columns must be filled in by the person who reviewed the result, in their own words: graders
check that we understand it.

Before filling in a row, go through the integrity and security checks of the AI guidelines: it compiles
with Java 21 / Spring Boot 3, follows the brief's rules (completed **and** invoiced, quote ≠ invoice ≠
payment), uses `BigDecimal` and enums, throws our own exceptions, adds no dependency without the team
agreeing, has no secrets and no SQL built from strings.

People: **A** Nicolas (foundation, customers, appointments) · **B** Laura (repair orders, roles, locking,
reminders) · **C** Rodrigo (parts, quotes, invoices, payments, web pages) · **D** Iciar (mechanic pay,
audit view, demo data, QA, documentation).

## Template

| Who | Where in the code | Tool | What you asked for | What you changed | How you tested it |
|---|---|---|---|---|---|
| A–D | `Class.method` (step) | Claude / ChatGPT / Copilot | The prompt in one line | What you rewrote, fixed or removed after reading it | Test classes and number of tests; a test you broke on purpose to see it fail |

## 1. Writing one method, class or test at a time, from our own design

The design (classes, rules, endpoints, step plan) came from the project guide and our step plan; the AI
wrote the code for one step or class, and the owner read, changed and tested it.

| Who | Where in the code | Tool | What you asked for | What you changed | How you tested it |
|---|---|---|---|---|---|
| A | Project skeleton, `pom.xml`, `application.properties` (A1) | Claude | Folder structure and Maven setup for Spring Boot 3 / Java 21 with H2 and JaCoCo | Reviewed the dependency list, Java target, H2 settings, JaCoCo execution and Maven wrapper; kept the project target at Java 21. | `mvn clean test`: 42 tests passed; JaCoCo report generated at `target/site/jacoco/index.html`. |
| A | `model/enums/*` (A2) | Claude | Enums for roles, specialties and all statuses, with allowed status transitions | Kept the six required enums and the useful `AppointmentType` and `AuditAction` additions; checked the transition methods against the appointment/status services. | Full suite passed; appointment lifecycle coverage is in `AppointmentServiceTest`. |
| A | `exception/*`, `GlobalExceptionHandler`, `ErrorResponse` (A3) | Claude | Custom exception hierarchy grouped by HTTP status, central handler, consistent error body | Reviewed the hierarchy and handler mappings; confirmed validation errors use `fieldErrors` and unexpected errors do not expose exception details. | `GlobalExceptionHandlerTest`, `CustomerControllerTest`, and live 400/409/404 smoke responses passed. |
| A | `Customer`, `Vehicle`, `AppUser`, `Mechanic` + repositories (A4) | Claude | Encapsulated entities with validation in constructors | Reviewed constructor validation, normalized licence plates, IDs and repository interfaces; no production changes were needed. | `CarWorkshopApplicationTests.contextLoads` passed and the live app initialized all six repositories with H2. |
| A | `TestData` (A5) | Claude | Shared test builders and a fixed clock | Reviewed the builders, fixed clock and mocked-save helpers; confirmed they keep service tests deterministic. | Used by the service tests; full suite passed without timing or network dependencies. |
| A | `CustomerService`, `VehicleService`, `MechanicService` + controllers (A6) | Claude | Register/search/update customers and vehicles, unique plate, IDs like CUS-0001 | Reviewed duplicate email/plate checks, mileage rule, audit calls and DTO mappings; fixed only documentation/ignore-file issues outside the services. | `CustomerServiceTest`, `VehicleServiceTest`, `MechanicServiceTest`, plus live customer/vehicle/mechanic requests passed with 201 responses. |
| A | `AuditEntry`, `AuditService` (A7) | Claude | Audit log that skips unchanged values (BigDecimal 200 = 200.00) | Reviewed all four reusable audit methods and the scale-insensitive value comparison. | `AuditServiceTest` passed, including the `200` versus `200.00` case. |
| A | `Appointment`, `AppointmentService` + controller (A8) | Claude | Booking with overlap detection, reschedule, status changes | Reviewed overlap boundaries, cancelled appointments, rescheduling to `PENDING`, and lifecycle transitions. | `AppointmentServiceTest` (12 tests) passed; live booking returned 201, overlap returned 409, and touching slots returned 201. |
| A | `docs/user-guide/receptionist.md` (A10) | Claude | Receptionist section of the user guide | Reviewed the endpoint examples and confirmed the temporary `X-User-Id` convention and appointment workflow are documented. | Followed the main requests from `docs/requests/person-a.http` against the live app on port 8081. |
| A | Role checks in `CustomerService`, `VehicleService`, `MechanicService`, `AppointmentService` (from the review in section 4) | Claude | Add `AccessPolicy.requireAnyRole(...)` to every change | | 4 new unit tests (forbidden role → 403, nothing saved) |
| B | _To be filled in by Person B (B1–B8)_ | | | | |
| B | `RepairOrder.removeJob`, `RepairJob.hasRecordedWork`, `RepairOrderService.removeJob`, `DELETE /api/repair-orders/{code}/jobs/{id}` (from the review in section 4) | Claude | Let a job added by mistake be removed while nothing is recorded on it | | `RepairOrderTest` (2 tests), `RepairOrderServiceTest` (2 tests) |
| B | `service/event/RepairOrderStatusChanged`, `RepairJobRemoving`, publishing in `RepairOrderService` (from the review in section 4) | Claude | Let other modules react to order changes without `RepairOrderService` depending on them | | `RepairOrderServiceTest.everyStatusChangeIsPublishedForOtherModules` |
| C | `SparePart`, `SparePartService`, `SparePartController`, `/api/parts` (C1) | Claude | Stock with reserve / use / release, low-stock warning, no negative stock, `@Version` | | `SparePartTest` (7), `SparePartServiceTest` (4) |
| C | `PartUsage`, `PartUsageStatus`, `PartUsageService`, parts endpoints (C2) | Claude | Parts on repair jobs whose status follows the order (planned, reserved, used, released) and reacts to order events | | `PartUsageTest` (3), `PartUsageServiceTest` (8) |
| C | `Quote`, `QuoteStatus`, `QuoteService`, `QuoteController` (C3) | Claude | Quote = labour estimate + planned parts, DRAFT → SENT → APPROVED / REJECTED, moving the order status | | `QuoteTest` (3), `QuoteServiceTest` (6) |
| C | `CostCalculator`, `CostService`, `GET .../costs` (C3) | Claude | Estimate vs actual with BigDecimal, warning above the approved quote | | `CostCalculatorTest` (4), `CostServiceTest` (3) |
| C | `Invoice`, `Payment`, `InvoiceService`, `PaymentService`, `InvoiceController` (C4) | Claude | Invoice from actual costs, block above the quote unless accepted, payments, outstanding balance, overpayment | | `InvoiceTest` (6), `InvoiceServiceTest` (7), `PaymentServiceTest` (4) |
| C | `DashboardService`, `DashboardController`, `templates/dashboard.html` (C6, bonus) | Claude | Thymeleaf dashboard with the indicators of Appendix H | | `DashboardServiceTest`, `DashboardControllerTest` |
| C | `TestData` builders, `TestAccess` | Claude | Test builders for parts, quotes, invoices and a real AccessPolicy for tests | | Used by all C tests |
| C | `docs/user-guide/parts-manager.md`, `quotes-and-billing.md`, `person-c.http`, `design-decisions-person-c.md` (C7) | Claude | Parts Manager guide, billing guide, request examples, design decisions | | Followed `person-c.http` against the running app |
| C | `WebPageController`, `templates/fragments.html` + 8 page templates, links on `dashboard.html`, `InvoiceService.findInvoiceForOrder` (bonus) | Claude | Read-only web pages with a navigation bar so the dashboard links to customers, appointments, orders, parts, invoices and mechanics | | `WebPagesTest` (renders every page with the DataLoader demo data); clicked through every link in the browser |
| C | `WebLoginController`, session fallback in `HeaderUserContext`, `WebControllerAdvice`, `templates/login.html`, `error-page.html` (final stage) | Claude | Sign-in on the web pages that reuses `UserContext`, so the forms get the same role checks as the API; error pages instead of JSON | New session id on every sign-in; header still wins over the session | `WebPagesTest` (sign in / out, 403 and 404 pages), `HeaderUserContextTest` |
| C | `WebActionController`, `WebForms`, forms in every template, `audit.html`, `mechanic-pay.html` (final stage) | Claude | Create and change data from the web pages: customers, vehicles, appointments, mechanics, orders, jobs, hours, parts, quotes, invoices, payments, pay rule | Every form calls the existing service method; Post/Redirect/Get | `WebFormsFlowTest` (6): whole order through the forms to CLOSED, booking + confirm, conflict shown, wrong role, wrong number |
| C | `static/images/logo.svg`, navigation bar, `dashboard.css` (final stage) | Claude | Original logo (gear with a car) at the top of every page and as the favicon | | Rendered the SVG and looked at it; `WebPagesTest` checks it is on every page |
| C | `config/OpenApiConfig`, springdoc in `pom.xml` (D7 bonus) | Claude | Swagger UI for the REST API with an `X-User-Id` field | Checked the springdoc version is built for Spring Boot 3.5 | `CarWorkshopApplicationTests` starts the whole app with springdoc on `mvnw clean test`; open `/swagger-ui.html` to see it |
| C | `application.properties` (H2 file database, `ddl-auto=update`), `src/test/resources/config/application.properties`, `.gitignore` | Claude | Keep the data created in the app after stopping and starting it again | Tests keep their own in-memory database so they never change or depend on the real data; `DataLoader` already skips the demo data when customers exist | `DataLoaderTest` (no duplicates when run twice); restart the app and check a new customer is still there |
| C | `docs/diagrams/inheritance-*.puml`, `er_dot.py`, generated ER and domain PNGs, `inheritance.md`, `data-structure.md` | Claude | Inheritance diagrams, a data dictionary of every column, ER diagram drawn from `schema.sql` | Checked every class and method name in the diagrams against the code | Rendered and read each diagram |
| C | `report.md`, `user-guide.md`, `Team10_RunningInstructions.txt`, README, TODO (D10) | Claude | Assemble the final report, the user guide for all roles and the running instructions | Checked the demo figures (332.50, 282.50, 82.50, 105.00 → 78.75 / 26.25) and every role rule in the guide against `DataLoader` and the services | Reviewed by reading against the code; the demo scenario uses the same steps as `WebFormsFlowTest` |
| D | `docs/report/requirements.md`, `docs/diagrams/use-case.puml`, report skeleton, this log, contribution table (D1) | Claude | Requirements summary mapped from the main case to the workshop, use-case diagram, report structure | | Checked every feature and role against the project guide and the README endpoint list |
| D | `service/pricing/PaymentRule`, `PercentageRule`, `FixedFeeRule` (D2) | Claude | Strategy interface with a percentage rule and a fixed-fee rule in plain Java, BigDecimal, rejecting negative rates and rates above 100% with `InvalidPaymentRuleException` | | `PercentageRuleTest` (14), `FixedFeeRuleTest` (7); switched the rounding to `DOWN` on purpose and `calculate_roundsHalfUpToTwoDecimals` failed |
| D | `MechanicPayService`, `PaymentRuleSetting`, `PaymentRuleType`, `MechanicPayController`, pay DTOs (D3) | Claude | Mechanic pay for completed **and** invoiced orders on the invoiced labour, configurable rule with audited changes, split by hours with shares that add up to the cent, worksheet per period | | `MechanicPayServiceTest` (16), mechanic-pay steps in `BillingFlowIntegrationTest`; made COMPLETED orders eligible on purpose and `calculateForOrder_rejectsOrderThatIsCompletedButNotInvoiced` failed |
| D | `AuditLogService`, `AuditLogController`, `AuditEntryResponse`, `AuditLogResponse`, `JpaSpecificationExecutor` on `AuditEntryRepository` (D4) | Claude | Read-only audit view filtered by order (with its jobs, quotes, invoice, payments, locks), user and date, combinable, with a limit | | `AuditLogServiceTest` (9, `@DataJpaTest` on H2), audit steps in `BillingFlowIntegrationTest`; broke the job-prefix match on purpose and the by-order test failed |
| D | `config/DataLoader` (replaces `DemoUserSeeder`), `workshop.demo-data` (D5) | Claude | Start-up demo data: one user per role, John Smith with two cars, engine and bodywork mechanics, ~10 parts, an order with engine + bodywork jobs; no duplicates | | `DataLoaderTest` (6, `@DataJpaTest`), `DemoDataIntegrationTest` (4, whole app); started the JAR and checked the demo numbers with curl |
| D | `docs/diagrams/class-diagram.puml`, `class-diagram-design.puml`, `er-diagram.puml`, `schema.sql`, `docs/report/schema.md` (D8) | Claude | UML class diagrams (domain model, and services with patterns) and an ER diagram with schema notes, drawn from the code | | Exported the real DDL from Hibernate and checked every table, column size, FK and unique constraint against it; checked each rule listed under "kept in code" in its class |

## 2. Explaining an error message or a stack trace

| Who | Where in the code | Tool | What you asked for | What you changed | How you tested it |
|---|---|---|---|---|---|
| D | `config/DataLoader` (D5) | Claude | Why `DataLoaderTest` failed on the first version of the demo data | The jobs were saved as transient copies instead of through the order; they are now added to the order and saved with it | `DataLoaderTest` (6) passes; the failing test now guards against it |
| C | `BillingFlowIntegrationTest`, `RepairOrderFlowIntegrationTest` (review of main) | Claude | Why the flow tests passed alone but failed in the full suite | They shared `jdbc:h2:mem:carworkshop` with the tests that load the demo data, so the result depended on the order the test classes ran in; each now has its own H2 database | `mvn clean test`, run several times |
| C | `customer.html`, `appointments.html` and other form templates (final stage) | Claude | What the Thymeleaf template errors on the new form pages meant | The return path is now set with `th:with` once per page, and the default appointment start is formatted in the controller and passed as a value | `WebPagesTest` renders every page without template errors |
| _all_ | _Add a row each time you ask the AI to explain an error or stack trace_ | | | | |

## 3. Suggesting test cases or edge cases we may have missed

| Who | Where in the code | Tool | What you asked for | What you changed | How you tested it |
|---|---|---|---|---|---|
| A | Tests for A1–A8 (A9) | Claude | Unit tests in Arrange/Act/Assert style with Mockito, including edge cases (touching appointment slots, cancelled appointments, `200` vs `200.00`) | Reviewed the test scope and counted the current suite as 42 tests, including controller and startup integration tests. | `mvn clean test`: 42 passed, 0 failures, 0 errors, 0 skipped; service line coverage was 83% in JaCoCo. |
| A | Forbidden-role tests in `CustomerServiceTest`, `VehicleServiceTest`, `MechanicServiceTest`, `AppointmentServiceTest` (from the review in section 4) | Claude | A test per service that a user with the wrong role gets a 403 and nothing is saved | | 4 new unit tests |
| C | `BillingFlowIntegrationTest` (bonus) | Claude | Whole flow through HTTP: part → quote → work → invoice → payments → CLOSED, including overpayment and invoice above the quote | | `mvn test` |
| C | `WebFormsFlowTest`, `WebFormsTest` (final stage) | Claude | Cases for the web forms: appointment conflict, wrong role, wrong number, empty fields, a return path to another site | | `WebFormsFlowTest` (6), `WebFormsTest` |
| D | Extra tests for D2–D5 (D6): `MechanicPayServiceTest` (+8), `PaymentRuleSettingTest` (4), `AuditLogServiceTest` (+1), `DataLoaderTest` (+1), `DemoDataIntegrationTest` (+3) | Claude | Cover the cases JaCoCo showed untested: worksheet filter and default dates, missing invoice, no hours, rule edited in place, invalid default, open date ranges, rule endpoints over HTTP | | 278 tests pass on `mvn clean test`; D classes 100% lines; mutations (mechanic sees all shares, no 100% limit) each failed 3–6 tests |
| B | `RecordLockService` (integrity and security review, section 4) | Claude | How to prove the record lock under pressure | Suggested: an integration test where two threads call `acquireFor` on the same record at the same moment and exactly one succeeds. **Not written yet.** | |

## 4. Reviewing our code for bugs, readability or security issues

| Who | Where in the code | Tool | What you asked for | What you changed | How you tested it |
|---|---|---|---|---|---|
| A, B | Person A and Person B code (after B was merged) | Claude | Review A and B against the brief and the team's agreed rules | Found: no role checks on A's services; a job added by mistake could never be removed and blocked the order; `RepairOrderService` would have to depend on the parts module. Fixed by the rows marked "from the review in section 4" | Tests listed in sections 1 and 3 |
| C | `WebForms.safeReturnPath` (final stage) | Claude | Security review of the new forms | The `back` field could send the browser to another site (open redirect); return paths are now limited to this site (`//`, `\\` and absolute URLs refused) | `WebFormsTest`, `WebFormsFlowTest` |
| C | `config/OpenApiConfig`, `pom.xml` | Claude | Check that the springdoc version exists and matches Spring Boot 3.5 | Version 2.8.13 checked against its source; `OperationCustomizer.customize(Operation, HandlerMethod)` exists in that version | `CarWorkshopApplicationTests` |
| _all_ | Whole project (integrity and security checklist of the AI guidelines) | Claude | Review the project against every integrity and security check | Passed: `BigDecimal` for money, enums for statuses, completed **and** invoiced for pay, our own exceptions, no `printStackTrace`, no empty catch, JPQL with parameters only, `@Valid` on the API, role checks in the services, no secrets, fake data only. Found: the H2 console is open with an empty password; sign-in has no password (no BCrypt, no CSRF); the lock race is only tested with a mock; `server.error.include-message=always`. **To be decided by the team and fixed.** | |
