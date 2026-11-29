# User guide: Mechanic

Mechanics do the repair work. A repair order is split into **jobs**, and every job belongs to one
specialty: engine, bodywork or electrical. Mechanics see their jobs, log the hours they work,
and mark jobs as finished. The same section explains how repair orders are opened by reception and
how editing locks work, because mechanics meet both every day.

> Until login is added (step D7), every request names the user with the header
> `X-User-Id`, for example `X-User-Id: engine1`. The name must be an existing, active user.
> Without the header, every change answers `403 Forbidden`.
>
> To work on jobs, your user must be **linked to your mechanic record** (ask an administrator:
> `PUT /api/mechanics/MEC-001/user` with `{"username": "engine1"}`). The link tells the system
> your specialty.

Ready-made requests for every step: `docs/requests/person-b.http`.

## 1. The rule: only your own specialty

| You are | You can work on | You cannot |
|---|---|---|
| Engine mechanic (`ENGINE`) | Engine jobs | Bodywork or electrical jobs |
| Bodywork technician (`BODYWORK`) | Bodywork jobs | Engine or electrical jobs |
| Electrician (`ELECTRICAL`) | Electrical jobs | Engine or bodywork jobs |

"Work on" means: add a job of that type, change its description or estimate, log hours on it,
lock it, finish it and re-open it. Anything else answers **403 Forbidden**, for example:

```
Mechanic MEC-002 (BODYWORK) cannot edit a ENGINE job
```

Several mechanics of the same specialty can share one job, and one order can have jobs of several
specialties (for example an engine job and a bodywork job for the same car).

## 2. How a repair order moves

```
OPEN -> QUOTED -> APPROVED -> IN_PROGRESS -> COMPLETED -> INVOICED -> CLOSED
  \________\__________\______________> CANCELLED (before work starts)
```

| Step | Who | Request |
|---|---|---|
| Open an order for a vehicle | Reception, admin | `POST /api/repair-orders` with `vehicleCode`, `problemDescription`, optional `appointmentCode` |
| Add jobs | Reception, admin, or a mechanic of that specialty | `POST /api/repair-orders/RO-1001/jobs` |
| Assign mechanics to a job | Reception, admin | `POST /api/repair-orders/RO-1001/jobs/1/mechanics` with `mechanicCode` |
| Quote, approve, start work | Reception, admin | `PATCH /api/repair-orders/RO-1001/status` with `{"status": "QUOTED"}`... |
| Start work / complete the order | Also a mechanic **assigned** to the order | `{"status": "IN_PROGRESS"}` or `{"status": "COMPLETED"}` |
| Invoice, close | Finance (invoicing and payments) | Set automatically, not through this endpoint |

- A vehicle can only have **one active order** (OPEN, QUOTED, APPROVED or IN_PROGRESS) at a time.
- Only a mechanic of the right specialty can be assigned to a job, and only active mechanics.
- An order can be completed only when **every job is finished**. The customer then receives a
  **"car ready"** notice automatically (see section 6).

Adding a job, with the extra fields of each type (all optional):

```json
{
  "type": "ENGINE",
  "description": "Replace front brake pads",
  "estimatedHours": 2,
  "component": "Brakes"
}
```

| Type | Extra fields |
|---|---|
| `ENGINE` | `component` |
| `BODYWORK` | `bodyArea`, `paintRequired` (true/false) |
| `ELECTRICAL` | `electricalSystem`, `faultCode` (e.g. `P0562`) |

## 3. See your work

| What | Request |
|---|---|
| Orders you work on | `GET /api/repair-orders?mechanic=MEC-001` |
| One order: jobs, mechanics, hours per mechanic | `GET /api/repair-orders/RO-1001` |
| All hours logged on an order | `GET /api/repair-orders/RO-1001/work-logs` |
| Active orders of the workshop | `GET /api/repair-orders` (also `?status=IN_PROGRESS`, `?vehicle=VEH-0001`, `?customer=CUS-0001`) |

Reading is always allowed, even when someone else is editing the order.

## 4. Log your hours

`POST /api/repair-orders/RO-1001/jobs/1/work-logs` with `X-User-Id: <you>`

```json
{ "hours": 2.5, "workDate": "2026-12-01", "notes": "Pads and discs replaced" }
```

- Hours are always logged **in your own name**: the system takes the mechanic from your user.
- You must be **assigned** to the job, and the job must be of your specialty.
- The order must be **IN_PROGRESS**, and the job not finished yet.
- One entry: more than 0 and at most 12 hours. `workDate` is optional (today), never in the future.
- Hours are used for the actual labour cost (hours × your hourly rate) and to split mechanic pay
  on shared orders, so every entry is written to the audit log.

## 5. Finish, re-open or change a job

| Action | Request | Rule |
|---|---|---|
| Finish a job | `POST /api/repair-orders/RO-1001/jobs/1/complete` | The job needs at least one work log |
| Re-open a finished job | `POST /api/repair-orders/RO-1001/jobs/1/reopen` | Only while the order is IN_PROGRESS |
| Change description / estimate | `PUT /api/repair-orders/RO-1001/jobs/1` with `description`, `estimatedHours` | Not on a finished job: re-open it first |

## 6. Editing locks: when an order is "read-only"

Two people editing the same record at the same time could overwrite each other's work.
To prevent that, **whoever edits a record holds a lock on it for 15 minutes**:

- The order itself (status, list of jobs, assigned mechanics) has one lock.
- **Each job has its own lock** (description, estimate, finish, re-open). So the engine mechanic and
  the bodywork technician can work on their own jobs of the same order at the same time.
- Every edit renews your lock for another 15 minutes.
- Logging hours does **not** take a lock (mechanics sharing a job can all log hours), but it is
  refused while someone else is editing that job.

If someone else holds the lock, you have **read-only** access: you can still view everything, but
changes answer **409 Conflict**:

```
Record RO-1001/JOB-1 is currently being edited by engine1. Please wait until it becomes
available (lock expires at 2026-12-01T09:15:00).
```

| What | Request |
|---|---|
| Who is editing the order? | `GET /api/repair-orders/RO-1001/lock` → `lockedBy`, `expiresAt`, `readOnly` |
| Who is editing a job? | `GET /api/repair-orders/RO-1001/jobs/1/lock` |
| "I am going to edit" (take the lock) | `POST .../lock` |
| "I am done" (release it) | `DELETE .../lock` |

Please **release the lock when you finish**, so colleagues do not have to wait. If you forget, the
lock simply expires after 15 minutes of inactivity. An administrator can release anyone's lock
(this is recorded in the audit log).

## 7. Notifications the customer receives

- **Appointment reminder**: every 15 minutes the system sends a reminder for each pending or
  confirmed appointment starting in the next 24 hours. Reception can send them immediately with
  `POST /api/notifications/appointment-reminders`. A rescheduled appointment gets a new reminder.
- **"Car ready"**: sent when the order becomes COMPLETED.
- Each notification is sent only once. History: `GET /api/notifications?reference=RO-1001`.
- For now notifications are written to the application log (stand-in for e-mail/SMS) and stored
  in the database.

## 8. Use spare parts

While the order is IN_PROGRESS, a mechanic of the job's specialty records the parts they use:

- A part that was planned in the quote (it is RESERVED for the order):
  `POST /api/repair-orders/RO-1001/jobs/7/parts/{lineId}/consume`
- An extra part that was not planned: `POST /api/repair-orders/RO-1001/jobs/7/parts`
  with `{"partCode": "PRT-0001", "quantity": 1}`. It is taken from stock straight away.
- `GET /api/repair-orders/RO-1001/parts` shows every part line of the order and its status.

If there are not enough units in stock the answer is `422` (*"Not enough stock for part..."*): tell the
parts manager. If the part makes the order more expensive than the approved quote, the answer contains a
`costWarning`: tell reception so they can call the customer. See `parts-manager.md` for how the stock works.

## Common error messages

| Status | Example | What to do |
|---|---|---|
| 400 | `Mechanic MEC-002 (BODYWORK) cannot be assigned to a ENGINE job` | Assign a mechanic of the job's specialty |
| 400 | `One entry can be at most 12 hours` | Split the hours into several entries |
| 403 | `Mechanic MEC-002 (BODYWORK) cannot edit a ENGINE job` | Only the job's specialty can do this |
| 403 | `Unknown user 'engine9'` / `This action requires a user` | Check the `X-User-Id` header |
| 403 | `User 'engine1' is not linked to a mechanic` | Ask an administrator to link your user |
| 404 | `Job not found: 7 in repair order RO-1001` | Check the job ID belongs to that order |
| 409 | `Record RO-1001 is currently being edited by reception1...` | Wait, or ask them to release the lock |
| 409 | `Vehicle VEH-0001 already has an active repair order: RO-1001` | Add jobs to the existing order |
| 422 | `Repair order RO-1001 is OPEN: hours can only be logged while it is IN_PROGRESS` | Ask reception to start the work |
| 422 | `Repair order RO-1001 still has unfinished jobs` | Finish every job first |
