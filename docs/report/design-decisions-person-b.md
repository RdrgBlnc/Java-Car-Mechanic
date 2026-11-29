# Design decisions: Person B

## Repair jobs as a class hierarchy

`RepairJob` is abstract; `EngineJob`, `BodyworkJob` and `ElectricalJob` extend it and each one
returns its required `Specialty` (`getRequiredSpecialty()`), plus a few type-specific fields.
They are stored with **single-table inheritance** (`repair_jobs` with a `job_type` column), so an
order loads all its jobs with one query and no joins. The price is a few nullable columns.

## Mechanics are assigned per job, hours are logged per job

A job can have several mechanics (all of the job's specialty), and an order can have jobs of several
specialties. `WorkLog` links job + mechanic + hours + date, so:
- actual labour cost (Person C) = Σ hours × mechanic hourly rate (`WorkLog.getLabourCost()`);
- pay on shared orders (Person D) is split by `RepairOrder.getHoursByMechanic()`.

A mechanic who already logged hours cannot be removed from the job, so the pay split stays correct.

## Business rules live in the entities

The entities refuse invalid changes whoever calls them: wrong-specialty assignment, hours outside
IN_PROGRESS, more than 12 hours per entry, future work dates, completing an order with unfinished
jobs or no jobs. Services add the checks that need other data (who the user is, locks,
"one active order per vehicle").

## Who may do what (`AccessPolicy`)

| Action | Allowed |
|---|---|
| Open order, assign / unassign mechanics, quote / approve / cancel | RECEPTIONIST, ADMIN |
| Add a job | RECEPTIONIST, ADMIN, or a MECHANIC of that specialty |
| Change / finish / re-open a job | ADMIN, or a MECHANIC of that specialty |
| Log hours | only a MECHANIC of that specialty, in their own name, assigned to the job |
| IN_PROGRESS / COMPLETED | RECEPTIONIST, ADMIN, or a MECHANIC assigned to the order |
| INVOICED / CLOSED | not through the status endpoint: billing calls `transition(...)` |
| Link a mechanic to a user | ADMIN |
| Send reminders now | RECEPTIONIST, ADMIN |
| Read anything | everybody |

ADMIN is not allowed everything automatically: each action lists its roles explicitly, so a
permission is never granted by accident. Refusals are `UnauthorizedActionException` → 403.

## Current user

`UserContext` is an interface; `HeaderUserContext` reads `X-User-Id` (trimmed, lower case,
`system` when missing). `AccessPolicy` looks the user up in `AppUser` / `Mechanic`. Spring Security
(D7) only needs a new `UserContext` implementation. See also the update in
`design-decisions-person-a.md`.

## Notifications (F4)

- `NotificationSender` interface; `DbLogSender` (table `notification_log`) runs first, then
  `ConsoleSender` (application log, stand-in for e-mail/SMS). A new channel is one new class.
- **No duplicates**: (type, referenceCode) is unique in `notification_log`. Reminders use
  `APT-1001@<start time>` as reference, so a rescheduled appointment gets a new reminder.
- **At most once**: the database row is written first; once it exists the notification counts as
  sent and is never repeated, even if a later channel failed. We prefer missing a console line over
  spamming the customer.
- `NotificationDispatcher` uses its own transaction (`REQUIRES_NEW`) and `NotificationService`
  catches every error, so a notification problem can never undo completing a repair order.

## Temporary demo users

`DemoUserSeeder` creates `admin1`, `reception1`, `finance1`, `parts1`, `engine1`, `body1`,
`electric1` at start-up (`workshop.seed-users=true`) so the header works before the DataLoader
(D5). Person D can move them into the DataLoader and delete the class.
