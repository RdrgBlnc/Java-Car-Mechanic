# Inheritance diagrams

Three diagrams show every place the project uses inheritance or interfaces. The PlantUML sources are in
`docs/diagrams/inheritance-*.puml`; the PNG exports are in `docs/diagrams/png/`. The Mermaid versions
below render in Markdown viewers such as IntelliJ.

## 1. Repair jobs: abstract class and subclasses

![Repair job hierarchy](../diagrams/png/inheritance-repair-jobs.png)

`RepairJob` is an abstract JPA entity with the fields and behaviour every job shares: description,
estimate, assigned mechanics, logged hours, and the rules for completing and reopening a job. Each
specialty adds its own fields and says which specialty it needs through the abstract method
`getRequiredSpecialty()`.

- **Polymorphism.** `AccessPolicy.canWorkOn(mechanic, job)` compares `job.getRequiredSpecialty()` with
  the mechanic's specialty. It works for any kind of job, and a new kind of job (for example tyres)
  would be one new subclass and one enum value.
- **Persistence.** `@Inheritance(SINGLE_TABLE)`: all jobs are in the table `repair_jobs`, and the column
  `job_type` (`ENGINE`, `BODYWORK`, `ELECTRICAL`) says which subclass a row is. One table keeps the
  queries simple (a repair order's jobs in one select); the price is that each subclass's own columns
  are null for the other types.
- **Creation.** `RepairOrderService.buildJob(request)` picks the subclass with a `switch` on the type.

```mermaid
classDiagram
    class RepairJob {
        <<abstract>>
        -String description
        -BigDecimal estimatedHours
        -boolean completed
        -List~Mechanic~ mechanics
        -List~WorkLog~ workLogs
        +getRequiredSpecialty()* Specialty
        +assignMechanic(Mechanic)
        +logWork(...) WorkLog
        +markCompleted()
        +getTotalHours() BigDecimal
    }
    class EngineJob {
        -String component
        +getRequiredSpecialty() ENGINE
    }
    class BodyworkJob {
        -String bodyArea
        -Boolean paintRequired
        +getRequiredSpecialty() BODYWORK
    }
    class ElectricalJob {
        -String electricalSystem
        -String faultCode
        +getRequiredSpecialty() ELECTRICAL
    }
    RepairJob <|-- EngineJob
    RepairJob <|-- BodyworkJob
    RepairJob <|-- ElectricalJob
```

## 2. Exception hierarchy

![Exception hierarchy](../diagrams/png/inheritance-exceptions.png)

Every business error extends the abstract `WorkshopException` (unchecked). Five groups sit under it,
and `GlobalExceptionHandler` maps each **group** to one HTTP status, so a new exception only has to
extend the right group to get the right status and the standard `ErrorResponse` body. The web pages use
the same groups (`WebControllerAdvice`) to show an error page or a red message.

| Group | HTTP | Examples |
|---|---|---|
| `ResourceNotFoundException` | 404 | `CustomerNotFoundException`, `RepairOrderNotFoundException`, … (11) |
| `ConflictException` | 409 | `RecordLockedException`, `AppointmentConflictException`, `DuplicateResourceException`, `ActiveRepairOrderExistsException` |
| `BusinessRuleException` | 422 | `QuoteExceededException`, `InsufficientStockException`, `OrderNotEligibleForPaymentException`, `InvalidStatusTransitionException`, `OverpaymentException` |
| `UnauthorizedActionException` | 403 | wrong role, wrong specialty, not signed in |
| `InvalidRequestException` | 400 | `InvalidPaymentRuleException` |

```mermaid
classDiagram
    RuntimeException <|-- WorkshopException
    WorkshopException <|-- ResourceNotFoundException
    WorkshopException <|-- ConflictException
    WorkshopException <|-- BusinessRuleException
    WorkshopException <|-- UnauthorizedActionException
    WorkshopException <|-- InvalidRequestException
    ResourceNotFoundException <|-- CustomerNotFoundException
    ResourceNotFoundException <|-- RepairOrderNotFoundException
    ConflictException <|-- RecordLockedException
    ConflictException <|-- AppointmentConflictException
    BusinessRuleException <|-- QuoteExceededException
    BusinessRuleException <|-- InsufficientStockException
    BusinessRuleException <|-- OrderNotEligibleForPaymentException
    BusinessRuleException <|-- OverpaymentException
    InvalidRequestException <|-- InvalidPaymentRuleException
    <<abstract>> WorkshopException
    <<abstract>> ResourceNotFoundException
    <<abstract>> ConflictException
    <<abstract>> BusinessRuleException
```

## 3. Interfaces and implementations

![Interfaces](../diagrams/png/inheritance-interfaces.png)

| Interface | Implementations | Pattern / why |
|---|---|---|
| `PaymentRule` | `PercentageRule`, `FixedFeeRule` (records) | **Strategy**: `MechanicPayService` uses whichever rule finance configured, without knowing which one |
| `NotificationSender` | `ConsoleSender`, `DbLogSender` | `NotificationService` hands each reminder to `NotificationDispatcher`, which sends it through every sender (Spring injects the `List<NotificationSender>`); a new channel (email, SMS) is one new class |
| `UserContext` | `HeaderUserContext` | Services ask "who is the user?" without knowing whether the answer comes from the `X-User-Id` header (REST API) or the web sign-in (session). Spring Security could replace it without changing any service. |
| `JpaRepository`, `JpaSpecificationExecutor` | the repositories | Spring Data writes the implementation at start-up from the interface |

```mermaid
classDiagram
    class PaymentRule {
        <<interface>>
        +calculate(BigDecimal) BigDecimal
        +describe() String
    }
    PaymentRule <|.. PercentageRule
    PaymentRule <|.. FixedFeeRule
    class NotificationSender {
        <<interface>>
        +channel() String
        +send(Notification)
    }
    NotificationSender <|.. ConsoleSender
    NotificationSender <|.. DbLogSender
    class UserContext {
        <<interface>>
        +currentUsername() String
        +isSystem() boolean
    }
    UserContext <|.. HeaderUserContext
```
