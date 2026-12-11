# User guide: Receptionist (service advisor)

The receptionist is the first person a customer talks to. They register customers and their
vehicles, keep the list of mechanics up to date and manage the appointment calendar.

> This guide shows the REST API. On the web pages, sign in at `/login` and use the forms instead
> (see `user-guide.md`). In the API, every request identifies the user with the header
> `X-User-Id`, for example `X-User-Id: reception1`. This name appears in the audit log.
> Changes need a user with role RECEPTIONIST or ADMIN (otherwise 403 Forbidden); the hourly rate
> of a mechanic can only be changed by FINANCE or ADMIN. Reading needs any signed-in user.
> Repair orders (opening an order, adding jobs, assigning mechanics) are described in
> `mechanic.md`, section 2.

## 1. Register a new customer

`POST /api/customers`

```json
{
  "firstName": "John",
  "lastName": "Smith",
  "phone": "+34 600 000 000",
  "email": "john@example.com",
  "address": "Madrid, Spain",
  "notes": "Prefers to be called in the morning"
}
```

- First name, last name and phone are required. Email, address and notes are optional.
- The system gives the customer a unique ID: **CUS-0001**, CUS-0002...
- Two customers cannot have the same email address.

## 2. Find a customer

`GET /api/customers?search=smith`

You can search by customer ID, full name, email or part of the phone number.
Without `search`, all customers are listed alphabetically by last name.

`GET /api/customers/CUS-0001` shows one customer with all their vehicles.

## 3. Update a customer

`PUT /api/customers/CUS-0001` with the same fields as when registering.
Every field that changes is written to the audit log (who changed it, when, old and new value).

## 4. Register a vehicle

`POST /api/customers/CUS-0001/vehicles`

```json
{
  "licensePlate": "1234-ABC",
  "brand": "Seat",
  "model": "Leon",
  "manufactureYear": 2019,
  "mileageKm": 85000,
  "vin": "VSSZZZ5FZKR000001"
}
```

- The vehicle gets an ID: **VEH-0001**.
- The licence plate is stored without spaces or dashes in capitals (`1234ABC`) and must be unique.
- The VIN is optional, but when given it must have exactly 17 characters.
- Find a vehicle by plate: `GET /api/vehicles?plate=1234 abc` (spaces, dashes and case do not matter).

When updating a vehicle (`PUT /api/vehicles/VEH-0001`) the mileage can only go up.
The licence plate cannot be changed.

## 5. Maintain the mechanics

- Register: `POST /api/mechanics` with `firstName`, `lastName`, `specialty`
  (`ENGINE`, `BODYWORK` or `ELECTRICAL`) and `hourlyRate`. The mechanic gets an ID: **MEC-001**.
- List: `GET /api/mechanics` or `GET /api/mechanics?specialty=BODYWORK`.
- Deactivate someone who left: `POST /api/mechanics/MEC-001/deactivate`.
  Inactive mechanics cannot receive new appointments.

## 6. Book an appointment

`POST /api/appointments`

```json
{
  "customerCode": "CUS-0001",
  "vehicleCode": "VEH-0001",
  "mechanicCode": "MEC-001",
  "startTime": "2026-12-02T10:30:00",
  "durationMinutes": 45,
  "type": "INSPECTION",
  "notes": "Strange noise when braking"
}
```

- Types: `INSPECTION`, `DIAGNOSIS`, `REPAIR`, `MAINTENANCE`, `VEHICLE_PICKUP`.
- Duration: 15 to 480 minutes. The start time must be in the future.
- The vehicle must belong to the customer.
- **A mechanic cannot have two appointments at the same time.** If the slot overlaps with one of
  their pending or confirmed appointments, the system answers `409 Conflict` and names the clashing
  appointment. Back-to-back slots (10:00–11:00 and 11:00–12:00) are allowed.
- New appointments start as **PENDING** and get an ID: **APT-1001**.

## 7. Manage the calendar

| Action | Request | Rule |
|---|---|---|
| Today's calendar | `GET /api/appointments` | Add `?date=2026-12-02` for another day, `&mechanic=MEC-001` for one mechanic |
| Customer history | `GET /api/appointments?customer=CUS-0001` | Newest first |
| Confirm | `POST /api/appointments/APT-1001/confirm` | Only from PENDING |
| Reschedule | `PUT /api/appointments/APT-1001/reschedule` with `startTime` and `durationMinutes` | Only PENDING or CONFIRMED; goes back to PENDING so the customer re-confirms |
| Cancel | `POST /api/appointments/APT-1001/cancel` | Only PENDING or CONFIRMED |
| Complete | `POST /api/appointments/APT-1001/complete` | Only CONFIRMED, and only once it has started |
| No-show | `POST /api/appointments/APT-1001/missed` | Only once it has started |

Cancelled, missed and completed appointments free the mechanic's time slot.

## Common error messages

| Status | Example | What to do |
|---|---|---|
| 400 | `"fieldErrors": {"email": "Email is not valid"}` | Fix the field named in the message |
| 404 | `Customer not found: CUS-9999` | Check the ID |
| 409 | `Mechanic MEC-001 already has appointment APT-1002 from ... to ...` | Choose another time or mechanic |
| 409 | `Vehicle with licence plate '1234ABC' already exists` | Search for the existing vehicle |
| 422 | `Cannot change appointment APT-1001 from COMPLETED to CANCELLED` | The appointment is already closed |
