package com.narts.backend.order;

/** Life cycle of an order paid cash on delivery. */
public enum OrderStatus {
    /** Placed by the customer, not yet confirmed by the shop. */
    PENDING,
    /** The shop called/confirmed the order. */
    CONFIRMED,
    /** Handed to the delivery company. */
    SHIPPED,
    /** Delivered and paid in cash. */
    DELIVERED,
    /** Cancelled; its books were put back in stock. */
    CANCELLED
}
