# User guide: Quotes, invoices and payments

Quotes are made and recorded by the **receptionist**; invoices are issued by **finance**; payments can be
taken by finance or by the receptionist when the customer picks up the car.

> Every request identifies the user with the header `X-User-Id` (for example `reception1`, `finance1`).

Like Appendix E of the brief, the system keeps four amounts apart:

| Amount | Where it comes from |
|---|---|
| **Quoted** | The quote the customer approved: their budget |
| **Actual** | Hours logged × the mechanic's hourly rate + parts used |
| **Invoiced** | The actual cost, frozen when the invoice is issued |
| **Paid / outstanding** | Payments received / what is still owed |

## 1. Make a quote (receptionist)

First add the jobs (with their estimated hours) and the planned parts to the repair order.

`POST /api/repair-orders/RO-1001/quotes` (optional body `{"notes": "Valid for 15 days"}`)

- **Labour** = for every job, estimated hours × hourly rate. The rate is the highest rate of the
  mechanics assigned to the job, or the workshop's default rate (45.00 EUR,
  `workshop.default-labour-rate`) when nobody is assigned yet.
- **Parts** = planned parts × their unit price.
- The quote starts as **DRAFT** and gets an ID: **QUO-0001**. Making a new quote rejects older quotes
  of the same order that were still waiting.
- After changing jobs or parts, `POST /api/quotes/QUO-0001/recalculate` updates a DRAFT.

## 2. Send it and record the customer's answer (receptionist)

| Step | Request | Effect |
|---|---|---|
| Give it to the customer | `POST /api/quotes/QUO-0001/send` | Quote SENT, order OPEN → QUOTED |
| Customer accepts | `POST /api/quotes/QUO-0001/approve` | Quote APPROVED, order → APPROVED, planned parts reserved |
| Customer refuses | `POST /api/quotes/QUO-0001/reject` (optional `{"notes": "Too expensive"}`) | Quote REJECTED, order back to OPEN |

The approved quote cannot change any more: it is the customer's budget.

## 3. Follow the costs during the work

`GET /api/repair-orders/RO-1001/costs` shows, at any time:

```json
{
  "orderCode": "RO-1001", "orderStatus": "IN_PROGRESS",
  "quoteCode": "QUO-0001", "quotedTotal": 120.00,
  "actualLabour": 112.50, "actualParts": 25.00, "actualTotal": 137.50,
  "differenceFromQuote": 17.50, "remainingQuote": -17.50,
  "overQuote": true,
  "warning": "Repair order RO-1001: actual cost 137.50 EUR is above the approved quote of 120.00 EUR by 17.50 EUR. ..."
}
```

When the actual cost goes above the quote, the system **warns** (here, in the answer to any part that is
used, and in the log). Call the customer before going on.

## 4. Issue the invoice (finance)

When the order is COMPLETED: `POST /api/repair-orders/RO-1001/invoice`

- One invoice per order, with the actual labour and parts. It gets an ID: **INV-0001**, and the order
  becomes **INVOICED**.
- The order needs an approved quote.
- If the actual cost is **above the approved quote**, the invoice is refused (`422`) until the customer
  has accepted the difference. Then send `{"acceptOverQuote": true}`; the acceptance is written to the
  audit log.

`GET /api/invoices?outstanding=true` lists the invoices still (partly) unpaid, oldest first.

## 5. Record payments (finance or receptionist)

`POST /api/invoices/INV-0001/payments`

```json
{ "amount": 250.00, "method": "CARD", "reference": "TPV-55821" }
```

- Methods: `CASH`, `CARD`, `BANK_TRANSFER`. The payment gets an ID: **PAY-0001**.
- The invoice goes PENDING → PARTIALLY_PAID → **PAID**. When it is paid in full, the repair order is
  **CLOSED**.
- A payment above what is still owed is refused (`422`, *"Payment of 60.00 EUR is more than the
  50.00 EUR still owed on invoice INV-0001"*). Zero or negative amounts are refused (400).
- `200` and `200.00` are the same amount.

## Common error messages

| Status | Example | What to do |
|---|---|---|
| 400 | `Add at least one job to repair order RO-1001 before making a quote` | Add the jobs first |
| 403 | `User 'reception1' (RECEPTIONIST) is not allowed to do this` | Invoices: log in as finance |
| 409 | `Invoice with repair order 'RO-1001' already exists` | Look at the existing invoice |
| 422 | `actual cost 137.50 EUR exceeds the approved quote of 120.00 EUR` | Ask the customer, then `acceptOverQuote` |
| 422 | `Not enough stock for part PRT-0001: requested 4, available 1` (approving a quote) | Receive stock, then approve again |
