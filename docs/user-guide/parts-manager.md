# User guide: Parts Manager

The parts manager keeps the spare-parts catalogue and the stock. They can also put parts on repair jobs
and use parts during the work, like a mechanic.

> Until login is added (D7), every request identifies the user with the header `X-User-Id`,
> for example `X-User-Id: parts1`. Changes to the catalogue and the stock need the role PARTS_MANAGER
> or ADMIN (otherwise 403). Reading the catalogue needs any signed-in user.

## 1. How the stock works

Every part has three numbers:

| Number | Meaning |
|---|---|
| **Stock** | Units physically on the shelf |
| **Reserved** | Units held for repair orders whose quote was approved, not used yet |
| **Available** | Stock − reserved: what can still be promised to another order |

The stock can never go negative. When there are not enough available units, the system answers
`422 Unprocessable Entity`: *"Not enough stock for part PRT-0001: requested 5, available 2"*.

A part is **low on stock** when its available quantity is at or below its reorder level. It is then
marked `"lowStock": true`, listed by `GET /api/parts?lowStock=true`, shown on the dashboard and written
as a warning in the application log.

## 2. Add a part to the catalogue

`POST /api/parts`

```json
{
  "partNumber": "BOSCH-0986494",
  "name": "Brake pads (front)",
  "unitPrice": 12.50,
  "initialStock": 10,
  "reorderLevel": 2
}
```

- The part gets an ID: **PRT-0001**, PRT-0002...
- The part number (manufacturer reference) is stored in capitals and must be unique.
- The unit price is what the customer pays per unit, in EUR with at most 2 decimals.

## 3. Find parts

| Request | What it shows |
|---|---|
| `GET /api/parts` | All active parts, by name |
| `GET /api/parts?search=brake` | Parts whose name contains "brake" |
| `GET /api/parts?lowStock=true` | Parts to reorder |
| `GET /api/parts/PRT-0001` | One part with stock, reserved and available |

## 4. Receive goods

`POST /api/parts/PRT-0001/stock` with `{"quantity": 20}` adds 20 units to the stock. Every stock change
is written to the audit log.

## 5. Change name, price or reorder level

`PUT /api/parts/PRT-0001`

```json
{ "name": "Brake pads (front)", "unitPrice": 14.00, "reorderLevel": 4 }
```

A price change is audited. It does **not** change quotes or invoices that were already made: each part
line keeps the price from the moment it was added.

`POST /api/parts/PRT-0001/deactivate` removes a part from the catalogue. Parts already on jobs keep
their history.

## 6. Parts on repair jobs

Parts are put on a job of a repair order: `POST /api/repair-orders/RO-1001/jobs/{jobId}/parts`
with `{"partCode": "PRT-0001", "quantity": 2}`. What happens depends on the order's status:

| Order status | The part line becomes | Stock | Who |
|---|---|---|---|
| OPEN, QUOTED | **PLANNED**: it only counts in the quote | unchanged | Receptionist, parts manager, admin |
| APPROVED | **RESERVED** | reserved | Receptionist, parts manager, admin |
| IN_PROGRESS | **CONSUMED**: used now | taken from stock | Mechanic of the job's specialty, parts manager, admin |
| COMPLETED or later | not allowed | — | — |

- When the customer **approves the quote**, every planned part is reserved automatically. If one of them
  is not in stock, the approval fails (422) and nothing changes: order more first.
- A reserved part is used with `POST .../parts/{lineId}/consume` while the order is IN_PROGRESS.
- A part that is not needed is removed with `DELETE .../parts/{lineId}`: it becomes **RELEASED** and
  reserved units go back to available. A part that was already used cannot be removed.
- When an order is **cancelled** or **completed**, the parts that were reserved but not used are
  released automatically.
- `GET /api/repair-orders/RO-1001/parts` lists every part line of the order.

If using a part makes the order more expensive than the approved quote, the answer includes a
`costWarning` (see `quotes-and-billing.md`).
