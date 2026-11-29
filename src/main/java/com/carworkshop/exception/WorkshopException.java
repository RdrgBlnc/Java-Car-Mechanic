package com.carworkshop.exception;

/**
 * Root of every business exception in the application.
 *
 * Hierarchy (HTTP status in brackets, mapped in GlobalExceptionHandler):
 * <pre>
 * WorkshopException
 *  ├── ResourceNotFoundException (404)
 *  │     Customer/Vehicle/Mechanic/Appointment/RepairOrder/User NotFoundException
 *  ├── ConflictException (409)
 *  │     RecordLockedException, AppointmentConflictException, DuplicateResourceException
 *  ├── BusinessRuleException (422)
 *  │     QuoteExceededException, InsufficientStockException,
 *  │     OrderNotEligibleForPaymentException, InvalidStatusTransitionException
 *  ├── UnauthorizedActionException (403)
 *  └── InvalidRequestException (400)
 *        InvalidPaymentRuleException
 * </pre>
 */
public abstract class WorkshopException extends RuntimeException {

    protected WorkshopException(String message) {
        super(message);
    }
}
