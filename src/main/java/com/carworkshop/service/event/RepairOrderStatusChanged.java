package com.carworkshop.service.event;

import com.carworkshop.model.RepairOrder;
import com.carworkshop.model.enums.RepairOrderStatus;

/**
 * Published by RepairOrderService after every status change (Observer pattern).
 * Other modules react to it without RepairOrderService knowing them, for example
 * the parts module releases reserved stock when an order is CANCELLED.
 *
 * Listeners run synchronously, inside the same transaction: if one throws, the status change is rolled back.
 */
public record RepairOrderStatusChanged(RepairOrder order, RepairOrderStatus from, RepairOrderStatus to,
                                       String performedBy) {
}
