# AI usage log: Person C

Copy these rows into the team's AI usage log (step D1). Fill in the last two columns yourself after you
have reviewed, changed and tested the code. Graders check that you understand it.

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
