package com.carworkshop.service.event;

import com.carworkshop.model.RepairJob;

/**
 * Published by RepairOrderService just before a job is removed from its order.
 * A listener that keeps data about the job (for example parts used on it) can tidy it up,
 * or veto the removal by throwing a WorkshopException: the whole removal is then rolled back.
 */
public record RepairJobRemoving(RepairJob job, String performedBy) {
}
