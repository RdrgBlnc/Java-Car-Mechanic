# Design decisions: Person A

## Appointment rescheduling resets the status

When an appointment is rescheduled, its status is reset to `PENDING`, even if it was previously confirmed.

This ensures that the customer must confirm the new appointment time. A rescheduled appointment is therefore not treated as confirmed until the customer has explicitly accepted the new slot.

## Temporary current-user header

For now, controllers read the current user from the `X-User-Id` request header. The value is used by the audit service to record who created or changed a record.

This is a temporary integration decision that keeps controllers usable before authentication is implemented. Person B replaces this header-based approach in step B2 with the project's user/authentication mechanism.
