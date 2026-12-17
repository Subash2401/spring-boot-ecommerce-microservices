package com.subash.orderservice.kafka;

// Read from payment-events. Only the fields this service needs; Jackson ignores the rest.
public record PaymentEvent(Long orderId, Long userId, String status) {
}
