package com.subash.orderservice.kafka;

public record OrderEventItem(String productId, int quantity) {
}
