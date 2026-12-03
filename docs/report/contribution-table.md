# Team contribution table

Team 10. Every member committed their own steps; the Git history shows who did what.

| Member | Role in the team | Steps | Main deliverables | User guide / report sections |
|---|---|---|---|---|
| Nicolas | Person A – Foundation, customers & appointments | A1–A10 | Project setup, enums, exception hierarchy and `GlobalExceptionHandler`, `Customer` / `Vehicle` / `AppUser` / `Mechanic`, `TestData`, F1 customers and vehicles, `AuditService`, F3 appointments with overlap check | Receptionist guide, design decisions A |
| Laura | Person B – Repair orders, roles, locking & reminders | B1–B8 | `RepairOrder`, `RepairJob` hierarchy, `WorkLog`, `RecordLock`, `UserContext` and `AccessPolicy`, F2 repair orders, specialty rule, F8 locking, F4 reminders | Mechanic guide, locking and read-only section, design decisions B |
| Rodrigo | Person C – Spare parts, quotes, invoices & payments | C1–C7 | `SparePart` and F5 stock, `PartUsage`, `Quote`, `Invoice`, `Payment`, F6 quote vs actual cost, invoices and payments, Thymeleaf dashboard (bonus), review fixes; final stage: web pages with forms and sign-in, logo, Swagger UI, `WebPagesTest` / `WebFormsFlowTest`, inheritance and generated ER / domain diagrams, data structure | Parts manager and billing guides, design decisions C, user guide for all roles, final report assembly, running instructions |
| Iciar | Person D – Mechanic pay, integration, QA & docs | D1–D10 | Requirements and use cases, `PaymentRule` strategy, F7 mechanic pay, F9 audit view, `DataLoader`, UML and ER diagrams, QA lead | Requirements, schema, design decisions D, testing summary, README |

## Shared work

| Item | Who |
|---|---|
| Design (entities, packages, roles) | whole team |
| Code reviews and integration fixes | Rodrigo (review of A and B, flow-test database isolation), Iciar (D integration with B and C) |
| Presentation and demo video | _fill in at the end_ |
