# Design decisions: Person A

## Appointment rescheduling resets the status

When an appointment is rescheduled, its status is reset to `PENDING`, even if it was previously confirmed.

This ensures that the customer must confirm the new appointment time. A rescheduled appointment is therefore not treated as confirmed until the customer has explicitly accepted the new slot.

## Temporary current-user header

For now, controllers read the current user from the `X-User-Id` request header. The value is used by the audit service to record who created or changed a record.

This is a temporary integration decision that keeps controllers usable before authentication is implemented.

**Update (step B2, Person B):** controllers no longer read the header themselves. They ask the `UserContext` interface (`security` package) for the current username. Its implementation, `HeaderUserContext`, still reads `X-User-Id`, so every request works exactly as before; the username is trimmed and lower-cased so it matches `AppUser` usernames, and a missing header (or code running outside a request) becomes `system`. Role and specialty checks live in `AccessPolicy`, which looks the username up in `AppUser`/`Mechanic` and throws `UnauthorizedActionException` (403) when an action is not allowed. When Person D adds Spring Security (D7), only a new `UserContext` implementation is needed; controllers, services and `AccessPolicy` stay the same.

**Update (final version).** The web pages add a sign-in page (`/login`): the chosen user is kept in the
HTTP session and `HeaderUserContext` reads it when there is no header, so the web forms and the API use the
same role checks. There are still no passwords; Spring Security with BCrypt is listed as future work in
the report. The header is a demo stand-in, not authentication: anyone who knows a username can forge it.
The dashboard and web pages require a signed-in session (a visitor who is not signed in is sent to
`/login`), customer reads also check it in `CustomerService`, and `ApiSignInInterceptor` requires a known
user on every `/api` call, so nothing can be read anonymously. What each role may do is still checked in
the services.

## Role checks on customers, vehicles, mechanics and appointments

At first, Person A's endpoints only recorded *who* made a change; they did not check *whether* that user
was allowed to. Anyone, even without the header, could register customers or change a mechanic's hourly
rate, which feeds labour costs and mechanic pay. The services now call `AccessPolicy.requireAnyRole(...)`
(403 when the role is not allowed) before every change. Reading needs a signed-in user (any role).

| Action | Allowed roles |
|---|---|
| Register / update customers and vehicles | RECEPTIONIST, ADMIN |
| Register / deactivate mechanics ("maintains specialists" in the brief) | RECEPTIONIST, ADMIN |
| Change a mechanic's hourly rate | FINANCE, ADMIN |
| Book, reschedule, confirm, cancel an appointment, mark it missed | RECEPTIONIST, ADMIN |
| Mark an appointment completed | RECEPTIONIST, ADMIN, MECHANIC |
| Read anything | any signed-in user |

The checks are in the services, not the controllers, so they also hold when another service or a future
UI calls them. Background code (reminders) only reads, so it is not affected.
