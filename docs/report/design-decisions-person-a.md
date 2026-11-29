# Design decisions: Person A

## Appointment rescheduling resets the status

When an appointment is rescheduled, its status is reset to `PENDING`, even if it was previously confirmed.

This ensures that the customer must confirm the new appointment time. A rescheduled appointment is therefore not treated as confirmed until the customer has explicitly accepted the new slot.

## Temporary current-user header

For now, controllers read the current user from the `X-User-Id` request header. The value is used by the audit service to record who created or changed a record.

This is a temporary integration decision that keeps controllers usable before authentication is implemented.

**Update (step B2, Person B):** controllers no longer read the header themselves. They ask the `UserContext` interface (`security` package) for the current username. Its implementation, `HeaderUserContext`, still reads `X-User-Id`, so every request works exactly as before; the username is trimmed and lower-cased so it matches `AppUser` usernames, and a missing header (or code running outside a request) becomes `system`. Role and specialty checks live in `AccessPolicy`, which looks the username up in `AppUser`/`Mechanic` and throws `UnauthorizedActionException` (403) when an action is not allowed. When Person D adds Spring Security (D7), only a new `UserContext` implementation is needed; controllers, services and `AccessPolicy` stay the same.
