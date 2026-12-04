# AI usage log (team)

Every member adds one row per AI-assisted piece **while working**. The last two columns must be filled
in by the person who reviewed the code, in their own words: graders check that we understand it.

Before filling in a row, go through the integrity and security checks of the AI guidelines: it compiles
with Java 21 / Spring Boot 3, follows the brief's rules (completed **and** invoiced, quote ≠ invoice ≠
payment), uses `BigDecimal` and enums, throws our own exceptions, adds no dependency without the team
agreeing, has no secrets and no SQL built from strings.

## Template

| Where in the code | Tool | What you asked for | What you changed | How you tested it |
|---|---|---|---|---|
| `Class.method` (step) | Claude / ChatGPT / Copilot | The prompt in one line | What you rewrote, fixed or removed after reading it | Test classes and number of tests; a test you broke on purpose to see it fail |

## Person A – Foundation, customers and appointments (Nicolas)

| Where in the code | Tool | What you asked for | What you changed | How you tested it |
|---|---|---|---|---|
| Project skeleton, `pom.xml`, `application.properties` (A1) | Claude | Folder structure and Maven setup for Spring Boot 3 / Java 21 with H2 and JaCoCo | Reviewed the dependency list, Java target, H2 settings, JaCoCo execution and Maven wrapper; kept the project target at Java 21. | `mvn clean test`: 42 tests passed; JaCoCo report generated at `target/site/jacoco/index.html`. |
| `model/enums/*` (A2) | Claude | Enums for roles, specialties and all statuses, with allowed status transitions | Kept the six required enums and the useful `AppointmentType` and `AuditAction` additions; checked the transition methods against the appointment/status services. | Full suite passed; appointment lifecycle coverage is in `AppointmentServiceTest`. |
| `exception/*`, `GlobalExceptionHandler`, `ErrorResponse` (A3) | Claude | Custom exception hierarchy grouped by HTTP status, central handler, consistent error body | Reviewed the hierarchy and handler mappings; confirmed validation errors use `fieldErrors` and unexpected errors do not expose exception details. | `GlobalExceptionHandlerTest`, `CustomerControllerTest`, and live 400/409/404 smoke responses passed. |
| `Customer`, `Vehicle`, `AppUser`, `Mechanic` + repositories (A4) | Claude | Encapsulated entities with validation in constructors | Reviewed constructor validation, normalized licence plates, IDs and repository interfaces; no production changes were needed. | `CarWorkshopApplicationTests.contextLoads` passed and the live app initialized all six repositories with H2. |
| `TestData` (A5) | Claude | Shared test builders and a fixed clock | Reviewed the builders, fixed clock and mocked-save helpers; confirmed they keep service tests deterministic. | Used by the service tests; full suite passed without timing or network dependencies. |
| `CustomerService`, `VehicleService`, `MechanicService` + controllers (A6) | Claude | Register/search/update customers and vehicles, unique plate, IDs like CUS-0001 | Reviewed duplicate email/plate checks, mileage rule, audit calls and DTO mappings; fixed only documentation/ignore-file issues outside the services. | `CustomerServiceTest`, `VehicleServiceTest`, `MechanicServiceTest`, plus live customer/vehicle/mechanic requests passed with 201 responses. |
| `AuditEntry`, `AuditService` (A7) | Claude | Audit log that skips unchanged values (BigDecimal 200 = 200.00) | Reviewed all four reusable audit methods and the scale-insensitive value comparison. | `AuditServiceTest` passed, including the `200` versus `200.00` case. |
| `Appointment`, `AppointmentService` + controller (A8) | Claude | Booking with overlap detection, reschedule, status changes | Reviewed overlap boundaries, cancelled appointments, rescheduling to `PENDING`, and lifecycle transitions. | `AppointmentServiceTest` (12 tests) passed; live booking returned 201, overlap returned 409, and touching slots returned 201. |
| Tests (A9) | Claude | Unit tests in Arrange/Act/Assert style with Mockito | Reviewed the test scope and counted the current suite as 42 tests, including controller and startup integration tests. | `mvn clean test`: 42 passed, 0 failures, 0 errors, 0 skipped; service line coverage was 83% in JaCoCo. |
| `docs/user-guide/receptionist.md` (A10) | Claude | Receptionist section of the user guide | Reviewed the endpoint examples and confirmed the temporary `X-User-Id` convention and appointment workflow are documented. | Followed the main requests from `docs/requests/person-a.http` against the live app on port 8081. |
| Role checks in `CustomerService`, `VehicleService`, `MechanicService`, `AppointmentService` (review fix) | Claude | Add `AccessPolicy.requireAnyRole(...)` to every change, plus tests for forbidden roles | | 4 new unit tests (forbidden role → 403, nothing saved) |

## Person B – Repair orders, roles, locking and reminders (Laura)

| Where in the code | Tool | What you asked for | What you changed | How you tested it |
|---|---|---|---|---|
| _To be filled in by Person B (B1–B8)_ | | | | |

### Fixes found in the review of Person B's code

| Where in the code | Tool | What you asked for | What you changed | How you tested it |
|---|---|---|---|---|
| `RepairOrder.removeJob`, `RepairJob.hasRecordedWork`, `RepairOrderService.removeJob`, `DELETE /api/repair-orders/{code}/jobs/{id}` | Claude | Let a job added by mistake be removed while nothing is recorded on it | | `RepairOrderTest` (2 tests), `RepairOrderServiceTest` (2 tests) |
| `service/event/RepairOrderStatusChanged`, `RepairJobRemoving`, publishing in `RepairOrderService` | Claude | Let other modules react to order changes without `RepairOrderService` depending on them | | `RepairOrderServiceTest.everyStatusChangeIsPublishedForOtherModules` |

## Person C – Spare parts, quotes, invoices and payments (Rodrigo)

| Where in the code | Tool | What you asked for | What you changed | How you tested it |
|---|---|---|---|---|
| `SparePart`, `SparePartService`, `SparePartController`, `/api/parts` (C1) | Claude | Stock with reserve / use / release, low-stock warning, no negative stock, `@Version` | | `SparePartTest` (7), `SparePartServiceTest` (4) |
| `PartUsage`, `PartUsageStatus`, `PartUsageService`, parts endpoints (C2) | Claude | Parts on repair jobs whose status follows the order (planned, reserved, used, released) and reacts to order events | | `PartUsageTest` (3), `PartUsageServiceTest` (8) |
| `Quote`, `QuoteStatus`, `QuoteService`, `QuoteController` (C3) | Claude | Quote = labour estimate + planned parts, DRAFT → SENT → APPROVED / REJECTED, moving the order status | | `QuoteTest` (3), `QuoteServiceTest` (6) |
| `CostCalculator`, `CostService`, `GET .../costs` (C3) | Claude | Estimate vs actual with BigDecimal, warning above the approved quote | | `CostCalculatorTest` (4), `CostServiceTest` (3) |
| `Invoice`, `Payment`, `InvoiceService`, `PaymentService`, `InvoiceController` (C4) | Claude | Invoice from actual costs, block above the quote unless accepted, payments, outstanding balance, overpayment | | `InvoiceTest` (6), `InvoiceServiceTest` (7), `PaymentServiceTest` (4) |
| `DashboardService`, `DashboardController`, `templates/dashboard.html` (C6, bonus) | Claude | Thymeleaf dashboard with the indicators of Appendix H | | `DashboardServiceTest`, `DashboardControllerTest` |
| `BillingFlowIntegrationTest` (bonus) | Claude | Whole flow through HTTP: part → quote → work → invoice → payments → CLOSED | | `mvn test` |
| `TestData` builders, `TestAccess` | Claude | Test builders for parts, quotes, invoices and a real AccessPolicy for tests | | Used by all C tests |
| `docs/user-guide/parts-manager.md`, `quotes-and-billing.md`, `person-c.http`, `design-decisions-person-c.md` (C7) | Claude | Parts Manager guide, billing guide, request examples, design decisions | | Followed `person-c.http` against the running app |
| `WebPageController`, `templates/fragments.html` + 8 page templates, links on `dashboard.html`, `InvoiceService.findInvoiceForOrder` (bonus) | Claude | Read-only web pages with a navigation bar so the dashboard links to customers, appointments, orders, parts, invoices and mechanics | | `WebPagesTest` (renders every page with the DataLoader demo data); clicked through every link in the browser |
| `BillingFlowIntegrationTest`, `RepairOrderFlowIntegrationTest` (review of main) | Claude | Check the latest main | Gave the two flow tests their own H2 database: they shared `jdbc:h2:mem:carworkshop` with the tests that load the demo data, so the result depended on the order the test classes ran in | `mvn clean test` |
| `WebLoginController`, session fallback in `HeaderUserContext`, `WebControllerAdvice`, `templates/login.html`, `error-page.html` (final stage) | Claude | Sign-in on the web pages that reuses `UserContext`, so the forms get the same role checks as the API; error pages instead of JSON | New session id on every sign-in; header still wins over the session | `WebPagesTest` (sign in / out, 403 and 404 pages), `HeaderUserContextTest` |
| `WebActionController`, `WebForms`, forms in every template, `audit.html`, `mechanic-pay.html` (final stage) | Claude | Create and change data from the web pages: customers, vehicles, appointments, mechanics, orders, jobs, hours, parts, quotes, invoices, payments, pay rule | Every form calls the existing service method; Post/Redirect/Get; return paths limited to this site | `WebFormsFlowTest` (6): whole order through the forms to CLOSED, booking + confirm, conflict shown, wrong role, wrong number, redirect to another site refused |
| `static/images/logo.svg`, navigation bar, `dashboard.css` (final stage) | Claude | Original logo (gear with a car) at the top of every page and as the favicon | | Rendered the SVG and looked at it; `WebPagesTest` checks it is on every page |
| `config/OpenApiConfig`, springdoc in `pom.xml` (D7 bonus) | Claude | Swagger UI for the REST API with an `X-User-Id` field | Checked the springdoc version is built for Spring Boot 3.5 | `CarWorkshopApplicationTests` starts the whole app with springdoc on `mvnw clean test`; open `/swagger-ui.html` to see it |
| `docs/diagrams/inheritance-*.puml`, `er_dot.py`, generated ER and domain PNGs, `inheritance.md`, `data-structure.md` | Claude | Inheritance diagrams, a data dictionary of every column, ER diagram drawn from `schema.sql` | Checked every class and method name in the diagrams against the code | Rendered and read each diagram |
| `report.md`, `user-guide.md`, `Team10_RunningInstructions.txt`, README, TODO (D10) | Claude | Assemble the final report, the user guide for all roles and the running instructions | Checked the demo figures (332.50, 282.50, 82.50, 105.00 → 78.75 / 26.25) and every role rule in the guide against `DataLoader` and the services | Reviewed by reading against the code; the demo scenario uses the same steps as `WebFormsFlowTest` |
| `application.properties` (H2 file database, `ddl-auto=update`), `src/test/resources/config/application.properties`, `.gitignore` | Claude | Keep the data created in the app after stopping and starting it again | Tests keep their own in-memory database so they never change or depend on the real data; `DataLoader` already skips the demo data when customers exist | `DataLoaderTest` (no duplicates when run twice); restart the app and check a new customer is still there |

## Person D – Mechanic pay, integration, QA and documentation (Iciar)

| Where in the code | Tool | What you asked for | What you changed | How you tested it |
|---|---|---|---|---|
| `docs/report/requirements.md`, `docs/diagrams/use-case.puml`, report skeleton, this log, contribution table (D1) | Claude | Requirements summary mapped from the main case to the workshop, use-case diagram, report structure | | Checked every feature and role against the project guide and the README endpoint list |
| `service/pricing/PaymentRule`, `PercentageRule`, `FixedFeeRule` (D2) | Claude | Strategy interface with a percentage rule and a fixed-fee rule in plain Java, BigDecimal, rejecting negative rates and rates above 100% with `InvalidPaymentRuleException` | | `PercentageRuleTest` (14), `FixedFeeRuleTest` (7); switched the rounding to `DOWN` on purpose and `calculate_roundsHalfUpToTwoDecimals` failed |
| `MechanicPayService`, `PaymentRuleSetting`, `PaymentRuleType`, `MechanicPayController`, pay DTOs (D3) | Claude | Mechanic pay for completed **and** invoiced orders on the invoiced labour, configurable rule with audited changes, split by hours with shares that add up to the cent, worksheet per period | | `MechanicPayServiceTest` (16), mechanic-pay steps in `BillingFlowIntegrationTest`; made COMPLETED orders eligible on purpose and `calculateForOrder_rejectsOrderThatIsCompletedButNotInvoiced` failed |
| `AuditLogService`, `AuditLogController`, `AuditEntryResponse`, `AuditLogResponse`, `JpaSpecificationExecutor` on `AuditEntryRepository` (D4) | Claude | Read-only audit view filtered by order (with its jobs, quotes, invoice, payments, locks), user and date, combinable, with a limit | | `AuditLogServiceTest` (9, `@DataJpaTest` on H2), audit steps in `BillingFlowIntegrationTest`; broke the job-prefix match on purpose and the by-order test failed |
| `config/DataLoader` (replaces `DemoUserSeeder`), `workshop.demo-data` (D5) | Claude | Start-up demo data: one user per role, John Smith with two cars, engine and bodywork mechanics, ~10 parts, an order with engine + bodywork jobs; no duplicates | | `DataLoaderTest` (6, `@DataJpaTest`), `DemoDataIntegrationTest` (4, whole app); first version saved jobs as transient copies and the test caught it; started the JAR and checked the demo numbers with curl |
| Extra tests for D2–D5 (D6): `MechanicPayServiceTest` (+8), `PaymentRuleSettingTest` (4), `AuditLogServiceTest` (+1), `DataLoaderTest` (+1), `DemoDataIntegrationTest` (+3) | Claude | Cover the cases JaCoCo showed untested: worksheet filter and default dates, missing invoice, no hours, rule edited in place, invalid default, open date ranges, rule endpoints over HTTP | | 278 tests pass on `mvn clean test`; D classes 100% lines; mutations (mechanic sees all shares, no 100% limit) each failed 3–6 tests |
| `docs/diagrams/class-diagram.puml`, `class-diagram-design.puml`, `er-diagram.puml`, `schema.sql`, `docs/report/schema.md` (D8) | Claude | UML class diagrams (domain model, and services with patterns) and an ER diagram with schema notes, drawn from the code | | Exported the real DDL from Hibernate and checked every table, column size, FK and unique constraint against it; checked each rule listed under "kept in code" in its class |
