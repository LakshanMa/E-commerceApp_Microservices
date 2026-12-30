package com.lakshan.order_service.order.model;

/**
 * Tracks how far an order got through the order saga.
 */
public enum OrderStatus {

    /** Saved, payment not completed yet. */
    PENDING,
    /** Payment completed. */
    CONFIRMED,
    /** A step failed and the reserved stock was released. */
    CANCELLED,
    /** A step failed and the stock could not be released. Needs manual correction. */
    COMPENSATION_FAILED
}
