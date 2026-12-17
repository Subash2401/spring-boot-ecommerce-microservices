package com.subash.productservice.kafka;

import java.math.BigDecimal;
import java.util.List;

// Read from order-events. Only the fields this service needs; Jackson ignores the rest.
public record OrderEvent(Long orderId, Long userId, BigDecimal totalAmount, String status,
		List<OrderEventItem> items) {
}
