package com.narts.backend.order;

import com.narts.backend.order.OrderDtos.OrderResponse;

/** Published when an order is placed; handled once the order is committed. */
public record OrderPlacedEvent(OrderResponse order, String customerEmail) {
}
