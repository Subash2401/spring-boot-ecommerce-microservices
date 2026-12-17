package com.subash.paymentservice.dto;

import java.math.BigDecimal;

public record PaymentEvent(Long orderId, Long userId, BigDecimal amount, String status, String transactionId) {
}
