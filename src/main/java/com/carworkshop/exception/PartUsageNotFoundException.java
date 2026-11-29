package com.carworkshop.exception;

/** The part line does not exist, or it does not belong to the job in the URL. */
public class PartUsageNotFoundException extends ResourceNotFoundException {

    public PartUsageNotFoundException(Long jobId, Long usageId) {
        super("Part line", usageId + " on job " + jobId);
    }
}
