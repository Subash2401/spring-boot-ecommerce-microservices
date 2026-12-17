package com.subash.paymentservice.dto;

import java.math.BigDecimal;

// Published to payment-events through the outbox
public record PaymentEvent(Long orderId, Long userId, BigDecimal amount, String status, String transactionId) {
}
