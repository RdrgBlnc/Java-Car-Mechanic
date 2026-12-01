# Car Repair Workshop Management System – Final report

Team 10 · CP2 final project · Spring Boot 3, Java 21, Maven, H2

Git repository: https://github.com/RdrgBlnc/Java-Car-Mechanic.git

This file is the skeleton of the PDF report (about 10–15 pages). Each section says where its content
comes from; D10 assembles the final text and exports it to PDF.

| # | Section | Source | Status |
|---|---|---|---|
| 1 | Introduction and topic choice | this file | to write (D10) |
| 2 | Requirements summary | `requirements.md` §1–5 | done (D1) |
| 3 | Use cases | `requirements.md` §6 + `../diagrams/use-case.puml` | done (D1) |
| 4 | UML class diagram | `../diagrams/class-diagram.puml`, `class-diagram-design.puml` | done (D8) |
| 5 | ER diagram and schema | `../diagrams/er-diagram.puml`, `schema.sql` + `schema.md` | done (D8) |
| 6 | Architecture and OOP design | `design-decisions-person-*.md` | to merge (D10) |
| 7 | Design decisions | `design-decisions-person-a.md`, `-b.md`, `-c.md`, `-d.md` | D10 |
| 8 | Record locking and read-only policy | `locking-and-read-only.md` | done (B8) |
| 9 | Money, quotes, invoices and mechanic pay | `design-decisions-person-c.md` + `design-decisions-person-d.md` | done (D3) |
| 10 | Exception handling and validation | this file | to write (D10) |
| 11 | Testing summary | this file + JaCoCo report | D9 |
| 12 | Known limitations and future work | this file | to write (D10) |
| 13 | AI usage log | `ai-usage-log.md` | template done (D1), rows by each member |
| 14 | Team contribution table | `contribution-table.md` | done (D1), update at the end |

---

## 1. Introduction

_The problem in two paragraphs, why we chose the car workshop topic, what the demo shows._

## 2. Requirements summary

See `requirements.md` (roles, F1–F9, business rules, non-functional requirements).

## 3. Use cases

Diagram: `docs/diagrams/use-case.puml`. Table of actors and use cases: `requirements.md` §6.

## 4. UML class diagram

Two diagrams, both drawn from the code:

- `docs/diagrams/class-diagram.puml`: the domain model. It shows the 20 entity classes with their fields
  and main methods, the `RepairJob` → `EngineJob` / `BodyworkJob` / `ElectricalJob` hierarchy, the
  status enums with `canTransitionTo`, and the multiplicities of the JPA mapping.
- `docs/diagrams/class-diagram-design.puml`: the layers (controller → service → repository → model)
  and the interfaces behind the patterns: `PaymentRule` (Strategy) with `PercentageRule` and
  `FixedFeeRule`, `NotificationSender` with `ConsoleSender` and `DbLogSender`, `UserContext` with
  `HeaderUserContext`, and the `RepairOrderStatusChanged` / `RepairJobRemoving` events (Observer).

_D10: export both to PNG and insert them here._

## 5. ER diagram and schema

See `schema.md`. It covers 18 tables (17 entity tables plus the `repair_job_mechanics` join table),
their keys, foreign keys and unique constraints, the allowed status changes, and the rules that are
checked in code rather than by the database. Diagram: `docs/diagrams/er-diagram.puml`. Exact DDL:
`docs/diagrams/schema.sql`, exported from Hibernate.

_D10: export the ER diagram to PNG and copy the "Tables" and "Status columns" tables in here._

## 6. Architecture and OOP design

- Layers: `controller` → `service` → `repository` → `model`; DTOs as records; rules in services and entities.
- Inheritance: `RepairJob` → `EngineJob`, `BodyworkJob`, `ElectricalJob` (single table).
- Interfaces and polymorphism: `PaymentRule` (Strategy), `NotificationSender`, `UserContext`.
- Observer: `RepairOrderStatusChanged` / `RepairJobRemoving` events.
- Encapsulation: validation in constructors (`DomainValidation`), no public setters for state.
- Enums with behaviour: `RepairOrderStatus.canTransitionTo`, `AppointmentStatus`.

## 7. Design decisions

_Merge the per-person files; keep one heading per decision with the reason._

## 8. Record locking and read-only policy

See `locking-and-read-only.md`.

## 9. Money, quotes, invoices and mechanic pay

_Rounding rules, quote vs invoice vs payment (Appendix E), over-quote warning and block, mechanic pay
eligibility (completed **and** invoiced) and the split by hours (Appendix F)._

## 10. Exception handling and validation

_Hierarchy diagram (`WorkshopException` → 404 / 409 / 422 / 400 / 403 groups), example error body,
validation `fieldErrors`, logging with SLF4J, no stack traces._

## 11. Testing summary

| Item | Value |
|---|---|
| Number of tests | _D9_ |
| Unit tests (service / model) | _D9_ |
| Integration tests (bonus) | _D9_ |
| JaCoCo line coverage, `service` package | _D9_ |
| `mvn clean test` on a clean clone | _D9: date, machine, result_ |
| JAR started on another machine | _D9: date, machine, result_ |

Coverage of the areas the guide requires:

| Area | Normal case | Edge / error case |
|---|---|---|
| Cost calculations (estimate vs actual, balance) | `CostCalculatorTest`, `CostServiceTest` | over quote, overpayment (`InvoiceTest`, `PaymentServiceTest`) |
| Mechanic payment rules | `PercentageRuleTest` (60% of 180 = 108.00), `FixedFeeRuleTest` | negative, zero and > 100% rates (`InvalidPaymentRuleException`); `MechanicPayServiceTest`: completed but not invoiced, in progress, no invoice, split rounding |
| Appointment conflicts | `AppointmentServiceTest` | overlap, touching slots, cancelled ignored |
| Record locking | `RecordLockServiceTest` | locked by other, released, expired |
| Role-based access | `AccessPolicyTest`, `RepairOrderServiceTest` | engine mechanic edits a bodywork job → 403 |
| Audit log view | `AuditLogServiceTest` (by order, user, date, open-ended dates, record; real H2) | unknown order, `from` after `to`, limit out of range, receptionist → 403 |
| Demo data at start-up | `DataLoaderTest` (scenario, codes, stock, invoice), `DemoDataIntegrationTest` (whole app) | run twice → no duplicates; demo data off; users off |
| Input validation | `RequestValidationTest`, `GlobalExceptionHandlerTest` | invalid fields → 400 with `fieldErrors` |

## 12. Known limitations and future work

_Collect from each design-decisions file (e.g. actual labour uses the current hourly rate)._

## 13. AI usage log

See `ai-usage-log.md`.

## 14. Team contribution table

See `contribution-table.md`.
