# Design decisions: Person D (mechanic pay)

## Payment rules as a Strategy (D2)

`PaymentRule` is an interface with one method, `calculate(eligibleAmount)`. `PercentageRule` and
`FixedFeeRule` are immutable records in `service/pricing`, plain Java with no Spring, so they are tested
without any mocks. A new kind of rule (e.g. a fee per hour) is one new class plus one value in
`PaymentRuleType`; nothing else changes.

- Every value is validated when the rule is created: a percentage must be > 0 and ≤ 100, a fee > 0.
  Otherwise `InvalidPaymentRuleException` (400). The value is rounded to 2 decimals **before** it is
  checked, so 0.001% is refused instead of silently becoming 0.00%.
- Money is `BigDecimal`, 2 decimals, HALF_UP, like the rest of the project (60% of 99.99 = 59.99).

## Which orders are paid (D3)

Only orders that are **completed and invoiced**: status INVOICED or CLOSED, with an invoice and with
logged hours. A COMPLETED order that finance has not invoiced yet is not paid, because its cost is not
final until the invoice freezes it. Anything else is `OrderNotEligibleForPaymentException` (422) with the
reason ("it is COMPLETED but not invoiced yet", "it is IN_PROGRESS...", "it has no invoice").

## What the percentage is applied to

The **labour on the invoice** (hours × hourly rate, frozen when the invoice was issued). Spare parts are
on the invoice too, but they are not the mechanics' work, so they are not paid on. Using the invoice
rather than recalculating also means a later change of a mechanic's hourly rate does not change the pay
of orders that are already invoiced.

## Shared orders: split by hours

The rule gives the pay for the **whole order**; it is then split by each mechanic's share of the logged
hours on all the order's jobs (`RepairOrder` work logs). Example: 3 h engine + 1 h bodywork, 108.00 pay
→ 81.00 and 27.00. A fixed fee is split the same way (50.00 → 37.50 and 12.50).

Rounding: each share is rounded **down** to the cent and the cents left over (always fewer than the
number of mechanics) go one by one to the mechanics with most hours, then by code. So the shares always
add up exactly to the order's pay: 100.00 between three equal mechanics is 33.34 + 33.33 + 33.33.

## Configuring the rule

There is one rule for the workshop, stored in `payment_rule_settings` (one row, `@Version` so two finance
users cannot overwrite each other silently: 409). Until finance changes it, the default from
`application.properties` is used (`workshop.mechanic-pay.rule-type=PERCENTAGE`, `rule-value=60.00`); a
wrong default stops the application at start-up. Every change is written to the audit log as
`PaymentRule / MECHANIC-PAY / rule: "60.00% of the eligible amount" → "fixed fee of 50.00 per order"`.

## Who may do what

| Action | Allowed |
|---|---|
| See the rule | any signed-in user |
| Change the rule | FINANCE, ADMIN |
| Pay of one order (all its mechanics) | FINANCE, ADMIN |
| Pay worksheet for a period (`/api/mechanic-pay`) | FINANCE, ADMIN (everybody, or `?mechanic=`); a MECHANIC only their own lines |

## Audit log view (D4)

`AuditService` (Person A) keeps writing the log; the view is a separate read-only `AuditLogService`, so
reading can never change an entry. `GET /api/audit` takes optional filters that are combined with AND:

| Filter | Matches |
|---|---|
| `order=RO-1001` | everything about the order: `RO-1001`, its jobs (`RO-1001/JOB-5`), its quotes, invoice and payments, and force-released locks (`RepairOrder:RO-1001`, `RepairJob:RO-1001/JOB-5`). Unknown order → 404 |
| `user=finance1` | who made the change (case ignored) |
| `from` / `to` | dates, both included; `from` after `to` → 400 |
| `entityType` / `entityId` | one kind of record or one record (`Mechanic` / `MEC-001`) |

- The filters are JPA `Specification`s, so the database does the filtering and no SQL is built from strings.
- Newest first, at most `limit` entries (default 200, maximum 1000); `totalMatches` says how many there are.
- Only FINANCE and ADMIN can read it: it shows rates, costs and who did what. Mechanics and reception get 403.
- An order's audit ids are collected from its quotes, invoice and payments when the query runs, so new
  record types that belong to an order need one line in `AuditLogService.orderFilter`.

## Demo data (D5)

- `config/DataLoader` replaces Person B's temporary `DemoUserSeeder` (same users, same
  `workshop.seed-users` property) and adds the workshop data (`workshop.demo-data`, on by default). The
  scenario follows the brief: one customer with several "cases" (John Smith, two cars), two specialties
  on one order, and numbers that reproduce Appendix E (charged ≠ paid ≠ outstanding) and Appendix F
  (60% pay, split by hours).
- RO-1001 is left IN_PROGRESS on purpose, so the demo can show the lock, the specialty rule, logging hours,
  the over-quote warning, invoicing and payments live; RO-1002 is already invoiced so mechanic pay, the
  outstanding balance, the audit log and the dashboard have data from the first second.
- The services check the current user's role and there is no user at start-up, so the loader uses the
  entities and repositories directly. The entities still validate every value, and the loader does what
  the services would (reserve parts on approval, audit entries for orders, quotes, invoice and payment).
- **No duplicates**: users are created only when missing; workshop data only when there are no customers.
  The database is a file kept between runs (`ddl-auto=update`), so the demo data is loaded on the first
  start only; a later start finds the customers and leaves everything as it is.
- Integration tests that build their own data switch it off (`workshop.seed-users=false`,
  `workshop.demo-data=false`); `DemoDataIntegrationTest` starts the whole app with it on, on its own
  in-memory database.

## Limitations

- Pay is calculated, not stored: there is no "paid to the mechanic" record yet, and the worksheet always
  uses the rule in force **now**. If finance changes the rule, past periods are recalculated with the new
  rule. Storing a payout per mechanic and period (with the rule used) would be the next step.
- One rule for all mechanics; a rule per specialty or per mechanic would be a `specialty` column on the
  setting.
