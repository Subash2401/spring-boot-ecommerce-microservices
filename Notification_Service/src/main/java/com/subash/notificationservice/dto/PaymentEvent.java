package com.subash.notificationservice.dto;

import java.math.BigDecimal;

// Read from payment-events. Only the fields this service needs; Jackson ignores the rest.
public record PaymentEvent(Long orderId, Long userId, BigDecimal amount, String status) {
}
