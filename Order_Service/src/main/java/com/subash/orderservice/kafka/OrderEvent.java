package com.subash.orderservice.kafka;

import java.math.BigDecimal;
import java.util.List;

public record OrderEvent(Long orderId, Long userId, BigDecimal totalAmount, String status,
		List<OrderEventItem> items, String cancellationReason) {
}
