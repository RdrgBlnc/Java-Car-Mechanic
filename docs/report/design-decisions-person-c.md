# Design decisions: Person C (spare parts, quotes, invoices, payments)

## Separate concepts for quote, invoice and payment

Appendix E of the brief shows why one "cost" field is not enough: 300 EUR charged, 250 EUR paid and
200 EUR of budget left are three different numbers. We keep separate entities:

| Entity | Code | Meaning | Changes after it is made? |
|---|---|---|---|
| `Quote` | QUO-0001 | Estimate the customer approves before the work (their budget) | DRAFT can be recalculated; SENT/APPROVED never |
| `PartUsage` | (id) | A spare part on a repair job: planned, reserved, used or released | Only its status |
| `Invoice` | INV-0001 | Actual cost of a completed order, frozen when issued | Only `paidAmount` / status |
| `Payment` | PAY-0001 | Money received for an invoice | Never |

`GET /api/repair-orders/{code}/costs` puts them side by side (estimate, quoted, actual, invoiced, paid,
outstanding).

## Money rules

- Every amount is a `BigDecimal` with **2 decimals, rounded HALF_UP** (`DomainValidation.requirePositiveAmount`,
  `requireNonNegativeAmount`). `double` is never used.
- Amounts are always compared with `compareTo`, never `equals`, so `200` and `200.00` are the same amount
  (`AuditService.sameValue`, `Invoice.registerPayment`).
- **Estimated labour** = Σ job estimated hours × rate. The rate is the *highest* hourly rate of the mechanics
  assigned to the job (a safe estimate, so the actual cost rarely goes above it), or the default
  `workshop.default-labour-rate` (45.00) when nobody is assigned yet.
- **Estimated parts** = Σ PLANNED and RESERVED part lines.
- **Actual labour** = Σ work-log hours × the mechanic's hourly rate (`WorkLog.getLabourCost()`, Person B).
- **Actual parts** = Σ CONSUMED part lines.
- A part line copies the part's **unit price when it is added**, so a later catalogue price change does
  not change quotes or invoices already calculated.
- Known limitation: actual labour uses the mechanic's *current* rate. If finance changes a rate while an
  order is in progress, the actual cost of that order changes too; the invoice freezes it.
- No VAT: all prices are final prices for the customer. VAT would be one more field on the invoice.

All the formulas are in one class without database access, `CostCalculator`, so they are unit tested
on their own (`CostCalculatorTest`).

## Estimate vs actual: warn, then block

- While the work goes on, the actual cost may go above the approved quote. The system **warns** but does
  not stop the mechanic (a car cannot be left half repaired): `GET .../costs` shows `overQuote` and a
  `warning`, and adding or using a part returns a `costWarning`, also written to the log.
- At **invoicing** it **blocks**: an invoice above the approved quote throws `QuoteExceededException` (422)
  unless the request says the customer accepted the difference (`acceptOverQuote: true`). That
  acceptance is stored on the invoice (`overQuoteAccepted`) and audited.
- An order needs an APPROVED quote to be invoiced, so there is always a budget to compare with.

## Stock

- `SparePart` keeps `stockQuantity` (on the shelf) and `reservedQuantity` (held for approved orders);
  available = stock − reserved. Every operation checks it, so stock can never go negative
  (`InsufficientStockException`, 422).
- The part line's status and the stock move together inside `PartUsage` (`reserve`, `consume`,
  `release`), so they can never get out of step:

  | Order status when the part is added | Part line |
  |---|---|
  | OPEN, QUOTED | PLANNED (only in the quote) |
  | APPROVED | RESERVED |
  | IN_PROGRESS | CONSUMED |

- **Concurrency**: every stock change runs in a `@Transactional` service method, and `SparePart` has a
  `@Version`. If two users change the same part at the same moment, the second transaction fails with an
  optimistic-locking error that the global handler turns into 409 ("changed by another user, try again").
  Nothing is half-saved and the stock stays correct.
- Low stock (available ≤ reorder level) is a flag on the part, a list (`?lowStock=true`), a dashboard tile
  and a log warning.

## How the parts module reacts to repair orders (Observer pattern)

`RepairOrderService` (Person B) publishes `RepairOrderStatusChanged` and `RepairJobRemoving` events;
`PartUsageService` listens:

| Event | Reaction |
|---|---|
| Order → APPROVED | Reserve every PLANNED part. Not enough stock → exception → the approval is rolled back |
| Order → CANCELLED or COMPLETED | Release every PLANNED/RESERVED part that was not used |
| Job about to be removed | Refuse if a part was used on it; otherwise release and delete its part lines |

This works whether the order is approved through a quote or through the status endpoint, and
`RepairOrderService` does not depend on the parts module.

## Life cycles

- Quote: DRAFT → SENT → APPROVED / REJECTED (`QuoteStatus.canTransitionTo`). Sending moves the order
  OPEN → QUOTED; approving moves it QUOTED → APPROVED; rejecting the only waiting quote moves it back to
  OPEN. A new quote rejects older DRAFT/SENT quotes of the same order.
- Invoice: PENDING → PARTIALLY_PAID → PAID (`Invoice.registerPayment`). Issuing it moves the order
  COMPLETED → INVOICED; the payment that completes it moves the order INVOICED → CLOSED. Both use
  `RepairOrderService.transition`, which does not take the order lock, so billing is never blocked by
  someone viewing the order.
- Overpayment (more than the outstanding amount) and any payment on a PAID invoice throw
  `OverpaymentException` (422); zero or negative amounts are refused (400). `Invoice` has a `@Version`,
  so two cashiers cannot register payments on the same invoice at the same moment.

## Who may do what

| Action | Roles |
|---|---|
| Catalogue and stock (add part, receive goods, price, deactivate) | PARTS_MANAGER, ADMIN |
| Plan / reserve / remove parts on a job (order OPEN, QUOTED, APPROVED) | RECEPTIONIST, PARTS_MANAGER, ADMIN |
| Use parts during the work (order IN_PROGRESS) | MECHANIC of the job's specialty, PARTS_MANAGER, ADMIN |
| Create, send, approve, reject quotes | RECEPTIONIST, ADMIN |
| Issue invoices | FINANCE, ADMIN |
| Record payments | FINANCE, RECEPTIONIST, ADMIN |
| Read parts, quotes, costs, invoices, the dashboard | any signed-in user |

## Dashboard (bonus, C6)

`GET /dashboard` (also `/`) is a Thymeleaf page with the indicators of Appendix H: registered customers,
today's appointments, active repair orders, parts low on stock and outstanding payments, with a table for
each. `DashboardService` only reads, through the other services, and turns entities into plain rows, so
the page does not depend on lazy loading and nothing on it can change data.
