# AI usage log (team)

Organised by the four uses of AI that the course guidelines allow. Each row says what we asked for, what
we changed after reading the result, and how we tested it. Before accepting any result we went through
the integrity and security checks of the guidelines (Java 21 / Spring Boot 3, the brief's rules,
`BigDecimal` and enums, our own exceptions, no new dependency without agreement, no secrets, no SQL
built from strings).

**Who:** A Nicolas · B Laura · C Rodrigo · D Iciar. **Tool:** Claude in every row.

## 1. Writing one method, class or test at a time, from our own design

| Who | Where in the code | What we asked for | What we changed | How we tested it |
|---|---|---|---|---|
| A | `pom.xml`, enums, exception hierarchy, `GlobalExceptionHandler`, entities, `TestData` (A1–A5) | Maven setup for Java 21 with H2 and JaCoCo; status enums with their allowed transitions; exceptions grouped by HTTP status; entities that validate in their constructors | Kept the Java 21 target and only the required enums plus `AppointmentType` and `AuditAction`; made unexpected errors return a fixed message with no details | `GlobalExceptionHandlerTest`, `CustomerControllerTest`, `CarWorkshopApplicationTests` |
| A | Customers, vehicles, mechanics, audit, appointments (A6–A8) | Unique plate and email, codes like CUS-0001, an audit that skips unchanged values, booking with an overlap check | Added a role check to every change after the review in section 4; checked that touching slots are allowed and cancelled appointments do not block | `CustomerServiceTest` (6), `AppointmentServiceTest` (13), `AuditServiceTest` (`200` = `200.00`) |
| B | Repair orders and jobs, roles, record lock, reminders (B1–B8) | Orders with engine, bodywork and electrical jobs (inheritance), role and specialty checks, a 15-minute edit lock, appointment reminders | Applied the team rules: the user comes from `UserContext`; an order cannot be COMPLETED while a job is unfinished. After the review: an empty job can be removed, and order events let the parts module react without being called | `RepairOrderTest` (17), `RepairOrderServiceTest` (33), `AccessPolicyTest` (8), `RecordLockServiceTest` (12), `NotificationServiceTest` (9) |
| C | Spare parts, quotes, costs, invoices, payments (C1–C4) | Stock reserve / use / release with no negative stock; quote DRAFT → SENT → APPROVED moving the order; invoice from the actual costs, blocked above the quote; payments with no overpayment | Kept the three money concepts apart (quote = budget, invoice = actual cost, payment = money received); parts are reserved only when the quote is approved; `BigDecimal`, 2 decimals, HALF_UP | `SparePartTest` (7), `QuoteServiceTest` (6), `InvoiceServiceTest` (7), `PaymentServiceTest` (4), `BillingFlowIntegrationTest` |
| C | Web interface: dashboard, pages, sign-in, forms, logo (C6 and bonus) | Thymeleaf pages for every role that call the same services as the API; sign-in kept in the session; an original SVG logo | New session id on every sign-in; the header wins over the session; Post/Redirect/Get on every form | `WebPagesTest` (4), `WebFormsFlowTest` (6), `WebFormsTest` (5), `HeaderUserContextTest` (5) |
| C | Swagger UI, H2 file database (bonus) | Swagger with an `X-User-Id` field; keep the data after a restart | Checked springdoc 2.8.13 is built for Spring Boot 3.5; the tests keep their own in-memory database so they never touch the real data | `CarWorkshopApplicationTests`, `DataLoaderTest`; restarted the app and the new customers were still there |
| D | Mechanic pay: `PaymentRule`, `PercentageRule`, `FixedFeeRule`, `MechanicPayService` (D2–D3) | Strategy pattern for a percentage or fixed-fee rule; pay split by hours; a worksheet per period | Only INVOICED or CLOSED orders are paid, not just COMPLETED; the leftover cent goes to the mechanic with most hours so the shares add up | `PercentageRuleTest` (14), `FixedFeeRuleTest` (7), `MechanicPayServiceTest` (16); making COMPLETED orders eligible on purpose made a test fail |
| D | Audit view and demo data: `AuditLogService`, `DataLoader` (D4–D5) | Audit filtered by order, user and dates; demo data at startup with no duplicates | Demo data loads only when there are no customers; jobs are saved through their order | `AuditLogServiceTest` (9), `DataLoaderTest` (6), `DemoDataIntegrationTest` (4) |
| C, D | Diagrams, report, user guide, running instructions (D1, D8, D10) | Use-case, class, ER and inheritance diagrams drawn from the code; final report and user guide | Checked every class, table and column against the code and the DDL Hibernate generates; checked the demo figures against `DataLoader` | Rendered and read every diagram; followed the user guide on the running app |

## 2. Explaining an error message or a stack trace

| Who | Where in the code | What we asked for | What we changed | How we tested it |
|---|---|---|---|---|
| D | `DataLoader` (D5) | Why `DataLoaderTest` failed on the first version of the demo data | The jobs were saved as transient copies instead of through their order; they are now added to the order and saved with it | `DataLoaderTest` passes and guards against it |
| C | `BillingFlowIntegrationTest`, `RepairOrderFlowIntegrationTest` | Why the flow tests passed alone but failed in the full suite | They shared one in-memory database with the tests that load the demo data, so the result depended on the test order; each now has its own database | `mvn clean test`, run several times |
| C | Form templates (`customer.html`, `appointments.html`) | What the Thymeleaf errors on the new form pages meant | The return path is set once with `th:with`; the default start time is formatted in the controller, not the template | `WebPagesTest` renders every page |

## 3. Suggesting test cases or edge cases we may have missed

| Who | Where in the code | What we asked for | What we changed | How we tested it |
|---|---|---|---|---|
| A, C | Role tests in the A services; `BillingFlowIntegrationTest`, `WebFormsFlowTest` | Which cases we were missing | Added a wrong-role test per service (nothing is saved) and flow tests for overpayment, an invoice above the quote, an appointment conflict and a redirect to another site | 4 role tests; both flow tests pass |
| D | `MechanicPayServiceTest`, `PaymentRuleSettingTest`, `AuditLogServiceTest`, `DataLoaderTest`, `DemoDataIntegrationTest` (D6) | Cover what JaCoCo showed as untested | Added tests for missing invoice, no hours, open date ranges, invalid default rule and the rule endpoints | D classes at 100% lines; each deliberate bug made 3–6 tests fail |
| B, C | `RecordLockConcurrencyTest` | How to prove the record lock works under pressure | Added a test where 8 users lock the same order at the same moment, each in its own thread and transaction | Exactly one gets the lock, the others get `RecordLockedException` (409), never a 500 |

## 4. Reviewing our code for bugs, readability or security issues

| Who | Where in the code | What we asked for | What we changed | How we tested it |
|---|---|---|---|---|
| A, B | A and B code after B was merged | Review against the brief and the team's rules | Found: no role checks in A's services; a job added by mistake blocked its order forever; the order service would have depended on the parts module. Fixed in the A and B rows of section 1 | The tests in sections 1 and 3 |
| all | Whole project, integrity and security checklist | Check every item of the checklist | Passed: `BigDecimal`, enums, completed **and** invoiced for pay, own exceptions, no empty catch or `printStackTrace`, parameterised JPQL only, `@Valid`, role checks in the services, no secrets, fake data. Fixed: the H2 console is off and its link is gone; the lock race is tested for real; the `back` field can no longer send users to another site. Kept as a known limitation (report §13): sign-in without passwords | `RecordLockConcurrencyTest`, `WebFormsTest`, `WebPagesTest` |
