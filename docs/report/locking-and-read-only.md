# Report section: Record locking and read-only access (F8)

*Person B. Code: `RecordLock`, `RecordLockRepository`, `RecordLockService`, `RepairOrderService`.*

## 1. The problem

Several people work on the same repair order at the same time: reception changes its status and
assigns mechanics, mechanics update their jobs and log hours, an administrator corrects details.
Without control, two users could load the same record, both change it, and the last save would
silently overwrite the first one (a *lost update*). The requirement is that a record being edited
by one user is **read-only for everyone else** until it is released or the lock expires
(15 minutes).

## 2. Design choice: pessimistic locks with a timeout, stored in the database

| Option | Why we did / did not choose it |
|---|---|
| Optimistic locking only (`@Version`) | Detects the conflict only when the second user saves, after they did the work. It does not give "read-only while someone else edits". |
| Database row locks (`SELECT ... FOR UPDATE`) | Last only as long as one transaction (one HTTP request). A user edits over several requests. |
| **Lock record in a table, with an expiry time** | Survives between requests, says *who* holds it and *until when*, works with any number of application instances because the database is shared. **Chosen.** |

`RecordLock` is a table row: `recordType`, `recordId`, `lockedBy`, `acquiredAt`, `expiresAt`.
It is generic (`recordType` + `recordId`), so other modules can lock quotes or invoices the same way.

## 3. Rules

1. **Edit = lock.** Every edit through `RepairOrderService` first calls
   `RecordLockService.acquireFor(type, id, user)`:
   - no lock → a new 15-minute lock is created for the user;
   - the user already holds it → it is **renewed** (another 15 minutes from now);
   - another user holds an active lock → `RecordLockedException` → **409 Conflict** with the
     holder's name and the expiry time; the edit is not applied;
   - the lock is **expired** → it is taken over by the new user.
2. **Read-only.** Reading is never blocked. `GET .../lock` returns `readOnly: true` when somebody
   else holds an active lock, so a client can grey out its edit buttons.
3. **Release.** The holder releases with `DELETE .../lock`. An ADMIN can force-release someone
   else's lock; this is written to the audit log (`RecordLock`, action `DELETED`). Releasing an
   unlocked record does nothing (idempotent).
4. **Timeout.** 15 minutes (`workshop.lock.timeout=15m`). Expired locks are ignored immediately;
   a scheduled task also deletes them every 5 minutes (`workshop.lock.cleanup-interval`).
5. **Permission first, then the lock.** The role/specialty check runs before the lock is taken,
   so a user who is not allowed to edit can never block a record.

### Granularity

| Lock | Record ID | Taken by |
|---|---|---|
| Order | `RO-1001` | status changes, adding jobs, assigning / unassigning mechanics |
| Job | `RO-1001/JOB-7` | changing a job, finishing it, re-opening it |
| none (check only) | job lock is checked | logging hours |

A single lock per order would make the engine mechanic wait for the bodywork technician even
though they work on different jobs. Logging hours only adds a new row and never overwrites
anybody's data, so it does not take a lock (several mechanics can log hours on a shared job),
but it is refused while another user is editing that job.

Status changes made by other services (invoicing, payments) through
`RepairOrderService.transition(...)` do not take the lock: a payment must not fail because
someone left an order open on screen.

## 4. Transactions and concurrency

- `RecordLockService` is `@Transactional` and **joins the caller's transaction**. Taking the
  lock and the edit are committed together; if the edit fails, the new lock is rolled back too.
- Two users locking a free record at the same moment: the **unique constraint**
  `(record_type, record_id)` lets only one insert succeed. The other gets a
  `DataIntegrityViolationException`, translated to the normal 409 response.
- Two users taking over the same expired lock at the same moment: `@Version` on `RecordLock`
  makes the second update fail (`OptimisticLockingFailureException`), mapped to 409 by the
  `GlobalExceptionHandler` ("changed by another user at the same time, try again").
- Time comes from the injected `Clock`, never from `LocalDateTime.now()`, so tests can move the
  clock forward (`MutableClock`) to test expiry exactly.

## 5. API

| Method | URL | Result |
|---|---|---|
| GET | `/api/repair-orders/{code}/lock` | `locked`, `lockedBy`, `acquiredAt`, `expiresAt`, `heldByYou`, `readOnly` |
| POST | `/api/repair-orders/{code}/lock` | take or renew (same users who may edit the order) |
| DELETE | `/api/repair-orders/{code}/lock` | release (holder, or ADMIN to force) → 204 |
| GET / POST / DELETE | `/api/repair-orders/{code}/jobs/{id}/lock` | same for one job (B4 specialty rule applies) |

## 6. How it is tested

| Test | What it proves |
|---|---|
| `RecordLockTest` | 15-minute expiry boundary (14:59 active, 15:00 expired), renew, take-over |
| `RecordLockServiceTest` (12 tests) | first editor gets the lock; another user is blocked (409) while active; the holder renews; an expired lock is taken over; release lets another user edit; others see `readOnly`; expired lock reported as free; only holder or ADMIN can release (audited); releasing an unlocked record is a no-op; simultaneous insert → 409 not 500; clean-up deletes expired rows |
| `RepairOrderRepositoryTest` | the unique constraint really allows one lock row per record; expired rows are deleted in H2 |
| `RepairOrderServiceTest` | which lock each operation takes; a locked order is not changed and not audited; an unauthorised user never takes a lock |
| `RepairOrderFlowIntegrationTest` | over HTTP: `engine1` gets 409 while `reception1` holds the order, sees `readOnly: true`, and succeeds after `reception1` releases it |

## 7. Limitations

- A user who closes the browser keeps the lock until it expires (at most 15 minutes).
- The user comes from the `X-User-Id` header until Spring Security (D7); anyone could send another
  name. Only the `UserContext` implementation changes when login is added.
- Locks are advisory for code that calls `transition(...)` directly (billing); this is deliberate.
