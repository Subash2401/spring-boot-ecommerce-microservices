package com.subash.productservice.kafka;

public record PaymentEvent(Long orderId, String status) {
}
