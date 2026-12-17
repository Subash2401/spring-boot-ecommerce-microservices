package com.subash.paymentservice.dto;

import java.math.BigDecimal;

// Read from order-events. Only the fields this service needs; Jackson ignores the rest.
public record OrderEvent(Long orderId, Long userId, BigDecimal totalAmount, String status) {
}
