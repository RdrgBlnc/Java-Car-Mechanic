# AI usage log

Grouped by the four uses of AI allowed in the course guidelines.

## 1. Writing one method, class or test at a time, from our own design

| Where in the code | Tool | What you asked for | What you changed | How you tested it |
|---------------------------|--------|----------------------|-------------------------|----------------------|
| `pom.xml`, enums, exceptions, entities (A1–A5) | Claude | Project setup and base classes | Kept Java 21; errors hide internal details | `GlobalExceptionHandlerTest`; app starts |
| `CustomerService`, `AppointmentService` (A6–A8) | Claude | Customers, vehicles, booking with overlap check | Added role checks; touching slots allowed | `AppointmentServiceTest` (13 tests) |
| `RepairOrderService`, `RepairJob` subclasses, `RecordLockService` (B1–B8) | Claude | Orders with typed jobs, specialty check, edit lock | No completing with unfinished jobs; empty jobs can be removed | `RepairOrderServiceTest` (33), `RecordLockServiceTest` (12) |
| `QuoteService`, `InvoiceService`, `PaymentService` (C1–C4) | Claude | Stock, quotes, invoices and payments | Kept quote, invoice and payment separate; `BigDecimal` | `InvoiceServiceTest` (7), `BillingFlowIntegrationTest` |
| `WebActionController`, templates (C6, bonus) | Claude | Web pages with sign-in and forms | New session on sign-in; links stay on our site | `WebFormsFlowTest` (6), `WebPagesTest` |
| `MechanicPayService.calculateForOrder` (D3) | Claude | Mechanic pay with a configurable rule | Only invoiced orders paid; leftover cent to most hours | `MechanicPayServiceTest` (16), incl. a completed-not-invoiced case |
| `AuditLogService`, `DataLoader` (D4–D5) | Claude | Audit filters and demo data | Demo data only loads into an empty database | `AuditLogServiceTest` (9), `DataLoaderTest` (6) |
| Diagrams and report (D1, D8, D10) | Claude | Diagrams from the code; report and user guide | Checked every name against the code | Compared each diagram with the code |

## 2. Explaining an error message or a stack trace

| Where in the code | Tool | What you asked for | What you changed | How you tested it |
|---------------------------|--------|----------------------|-------------------------|----------------------|
| `DataLoader` | Claude | Why `DataLoaderTest` failed | Saved jobs through their order | `DataLoaderTest` passes |
| `BillingFlowIntegrationTest` | Claude | Why tests failed only in the full suite | Gave each test its own database | `mvn clean test`, several runs |
| Form templates | Claude | Meaning of the Thymeleaf errors | Moved date formatting to the controller | `WebPagesTest` |

## 3. Suggesting test cases or edge cases we may have missed

| Where in the code | Tool | What you asked for | What you changed | How you tested it |
|---------------------------|--------|----------------------|-------------------------|----------------------|
| A services, flow tests | Claude | Missing edge cases | Added wrong-role, overpayment, over-quote and conflict tests | 4 role tests, 2 flow tests |
| D2–D5 tests (D6) | Claude | Cases JaCoCo marked untested | Tests for no invoice, no hours, open dates | D classes at 100% lines |
| `RecordLockConcurrencyTest` | Claude | How to test the lock under load | 8 users lock one order at the same time | One wins, the rest get 409 |

## 4. Reviewing our code for bugs, readability or security issues

| Where in the code | Tool | What you asked for | What you changed | How you tested it |
|---------------------------|--------|----------------------|-------------------------|----------------------|
| A and B code | Claude | Review against the brief | Added role checks, job removal, order events | Tests in sections 1 and 3 |
| Whole project | Claude | Integrity and security checklist | Closed the H2 console; no-password sign-in listed as a limitation | `RecordLockConcurrencyTest`, `WebPagesTest` |
