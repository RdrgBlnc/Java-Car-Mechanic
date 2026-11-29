package com.carworkshop.exception;

/** A status change that the life cycle does not allow (for example COMPLETED -> CANCELLED). */
public class InvalidStatusTransitionException extends BusinessRuleException {

    public InvalidStatusTransitionException(String entity, String identifier, Enum<?> from, Enum<?> to) {
        super("Cannot change " + entity + " " + identifier + " from " + from + " to " + to);
    }

    public InvalidStatusTransitionException(String message) {
        super(message);
    }
}
