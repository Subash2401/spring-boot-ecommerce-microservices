package com.subash.notificationservice.dto;

import java.math.BigDecimal;

public record PaymentEvent(Long orderId, Long userId, BigDecimal amount, String status) {
}
