package com.subash.orderservice.kafka;

import java.math.BigDecimal;
import java.util.List;

// Published to order-events through the outbox
public record OrderEvent(Long orderId, Long userId, BigDecimal totalAmount, String status,
		List<OrderEventItem> items, String cancellationReason) {
}
