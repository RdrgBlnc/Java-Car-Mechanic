package com.carworkshop.exception;

/** The job does not exist, or it does not belong to the repair order in the URL. */
public class RepairJobNotFoundException extends ResourceNotFoundException {

    public RepairJobNotFoundException(String orderCode, Long jobId) {
        super("Job", jobId + " in repair order " + orderCode);
    }
}
