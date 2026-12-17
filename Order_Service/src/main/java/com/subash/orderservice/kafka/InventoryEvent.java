package com.subash.orderservice.kafka;

public record InventoryEvent(Long orderId, String status) {
}
