# AI usage log: fixes found in the review of Person B's code

Copy these rows into the team's AI usage log (step D1). Fill in the last two columns after reviewing
and running the code.

| Where in the code | Tool | What you asked for | What you changed | How you tested it |
|---|---|---|---|---|
| `RepairOrder.removeJob`, `RepairJob.hasRecordedWork`, `RepairOrderService.removeJob`, `DELETE /api/repair-orders/{code}/jobs/{id}` | Claude | Let a job added by mistake be removed while nothing is recorded on it | | `RepairOrderTest` (2 tests), `RepairOrderServiceTest` (2 tests) |
| `service/event/RepairOrderStatusChanged`, `RepairJobRemoving`, publishing in `RepairOrderService` | Claude | Let other modules react to order changes without `RepairOrderService` depending on them | | `RepairOrderServiceTest.everyStatusChangeIsPublishedForOtherModules` |
