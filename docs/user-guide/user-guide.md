---
title: "Car Repair Workshop – User guide"
subtitle: "Team 10 – how each role signs in and what they can do"
---

# Car Repair Workshop – User guide

This guide explains how each role signs in and does their daily work in the web pages. Every action
is also available in the REST API; the detailed API guides are `receptionist.md`, `mechanic.md`,
`parts-manager.md` and `quotes-and-billing.md` in this folder, and the interactive API documentation is
at http://localhost:8080/swagger-ui.html.

## 1. Start the application

```
java -jar Team10_CarWorkshop.jar
```

Java 21 is the only requirement. Open **http://localhost:8080** in a browser. The application starts
with demo data (invented): customers John Smith and Mary Jones, three mechanics, eleven spare parts,
today's appointments and two repair orders. Everything is saved in the file `data/carworkshop.mv.db`
(in the folder you start the application from), so what you create is still there after a restart. To start
again from the demo data, stop the application and delete the `data` folder.

## 2. Sign in

1. Click **Sign in** (top right of every page) or open http://localhost:8080/login.
2. Click the user you want to be. There is one user per role:

| User | Name | Role | Typical work |
|---|---|---|---|
| `reception1` | Rita Reception | RECEPTIONIST | customers, vehicles, appointments, repair orders, quotes |
| `engine1` | Michael Brown | MECHANIC (engine) | engine jobs: hours, parts, finish |
| `body1` | Sara Lopez | MECHANIC (bodywork) | bodywork jobs |
| `electric1` | Ivan Ruiz | MECHANIC (electrical) | electrical jobs |
| `parts1` | Paula Parts | PARTS_MANAGER | spare parts and stock |
| `finance1` | Frank Finance | FINANCE | invoices, payments, rates, mechanic pay, audit log |
| `admin1` | Alex Admin | ADMIN | everything, force-release locks |

3. Your name and role appear in the navigation bar. **Sign out** returns to the sign-in page.

There are no passwords in this version (the same trust as the `X-User-Id` header of the API). You must
sign in to see any page: opening a page without signing in takes you to the sign-in page. **Mechanic pay**
and **Audit log** also need a FINANCE or ADMIN user. Every change checks your role: if you are not allowed,
the page shows a red message with the reason and nothing is saved.

**Messages.** After every form you come back to a page with a green message (done), an amber one
(done, but look at this, e.g. the cost is above the quote) or a red one (refused, with the reason).

**Editing lock.** When you change a repair order you hold its lock for 15 minutes (renewed with every
change). Other users see the order read-only with a bar "Read-only: … is editing this order". Click
**Finish editing (release lock)** when you are done so others can continue.

## 3. Receptionist (`reception1`)

**Register a customer.** *Customers* → **New customer** → first name, last name, phone (required), email,
address, notes → **Register customer**. The customer gets a code (CUS-0003…) and their page opens.

**Add a vehicle.** On the customer's page → **Add a vehicle** → plate, brand, model, year, mileage, VIN
(optional, 17 characters). A plate can only belong to one vehicle.

**Book an appointment.** *Appointments* → **Book an appointment** → choose the vehicle (listed under its
owner), the mechanic, start, duration (15–480 minutes), type and notes. If the mechanic already has an
appointment at that time the booking is refused and the red message names the other appointment.
On the calendar (use the date, mechanic filter and Previous / Next day) each appointment has buttons
**Confirm**, **Completed**, **No-show**, **Cancel** and **Open repair order**.

**Open a repair order.** From the customer's page (**Open order** next to a vehicle), from an
appointment, or *Repair orders* → **Open a repair order**. A vehicle can only have one active order.

**Prepare the order** (on the order's page):

1. **Add a job**: type (engine, bodywork, electrical), estimated hours, description and the detail of
   the type (component, body area + paint, or electrical system + fault code).
2. **Assign mechanic** to each job (only a mechanic of the job's specialty is accepted).
3. Add the **spare parts** the job will need (they are PLANNED).
4. **Create quote from the jobs and parts** → **Send to customer** → when the customer agrees,
   **Customer approves** (or **Reject** with a reason). Approving moves the order to APPROVED and
   reserves the parts.
5. **Change status** to IN_PROGRESS when the work starts, and **Finish editing** so the mechanics can work.

## 4. Mechanic (`engine1`, `body1`, `electric1`)

Open the order from *Repair orders* or the dashboard. You can only work on jobs of **your own
specialty** that you are assigned to, while the order is IN_PROGRESS.

- **Log hours**: hours (0.25–12 per entry), date (today or earlier) and what was done. Several mechanics
  can log hours on the same order.
- **Use parts**: click **Used** on a reserved part, or add a part (while the order is in progress it is
  used at once). If the cost goes above the approved quote, an amber warning appears; the work can go on.
- **Mark job done** when the job is finished (it needs logged hours).
- When every job is done, **Change status** to COMPLETED. The customer gets a "car ready" notice.
- **Release job lock** / **Finish editing** when you leave the order.

## 5. Parts manager (`parts1`)

*Spare parts*:

- **New spare part**: part number, name, unit price, initial stock and reorder level.
- **Receive stock**: enter the quantity in the row of the part → **Add**.
- **Low on stock only** lists the parts whose available quantity (stock – reserved) is at or below the
  reorder level; they are also on the dashboard.

## 6. Finance (`finance1`)

**Invoice.** Open a COMPLETED order → **Issue invoice**. The invoice is the actual cost (hours × rate +
parts used). If it is above the approved quote it is refused unless you tick *The customer accepted a
total above the approved quote*. The order becomes INVOICED.

**Payments.** On the order's page → **Record a payment**: amount (suggested: what is still owed), method
(cash, card, bank transfer) and reference. Partial payments are allowed; a payment above what is owed is
refused. When the invoice is paid the order becomes CLOSED. *Invoices* → **Still owed** lists the unpaid
invoices.

**Hourly rates.** *Mechanics* → change the rate in the mechanic's row → **Save**.

**Mechanic pay.** *Mechanic pay* shows, for a period (default: this month) and optionally one mechanic,
the pay of each completed **and** invoiced order, split by the hours each mechanic logged, and the totals
per mechanic. **Change the payment rule**: a percentage of the invoiced labour (e.g. 60) or a fixed fee per
order (e.g. 50.00). A percentage above 100 or a negative value is refused. Every change is in the audit
log. (A signed-in mechanic can open this page too, but only sees their own pay.)

**Audit log.** *Audit log* lists every change, newest first: who, when, which record, which field,
before and after. Filter by repair order (it also finds the order's jobs, quotes, invoice, payments and
locks), user, dates and record type. From an order's page, **History (audit log)** opens the log of that
order.

## 7. Admin (`admin1`)

The admin can do everything the other roles can, and:

- **Release a lock** held by another user (the order page shows **Release (admin)**); this is audited.
- Read the **audit log** and **mechanic pay**.
- Through the API: link a mechanic to a user account, deactivate mechanics and parts.

## 8. Try it: the demo scenario

1. Sign in as `reception1`. Open **RO-1001** (John Smith's Seat, IN_PROGRESS) from the dashboard.
2. Sign in as `engine1` in another browser (or a private window): open RO-1001, log 0.5 h on the brake job
   and click **Used** on the brake pads. Click **Finish editing**.
3. Sign in as `reception1`: on *Appointments*, book John's Toyota with Sara Lopez at the same time as
   one of her appointments → the conflict is refused with a red message. Book another time → green.
4. Sign in as `finance1`: open **RO-1002** (invoiced, 82.50 still owed) and record a payment of 82.50 →
   the order is CLOSED. Open *Mechanic pay* (RO-1002: 105.00 split 78.75 / 26.25) and *Audit log*.
5. Try something not allowed, e.g. as `engine1` register a customer → red message.
