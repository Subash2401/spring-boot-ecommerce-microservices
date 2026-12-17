package com.subash.orderservice.kafka;

public record PaymentEvent(Long orderId, Long userId, String status) {
}
