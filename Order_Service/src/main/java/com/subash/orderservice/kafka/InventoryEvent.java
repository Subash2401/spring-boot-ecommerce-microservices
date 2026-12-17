package com.subash.orderservice.kafka;

// Read from inventory-events. Only the fields this service needs; Jackson ignores the rest.
public record InventoryEvent(Long orderId, String status) {
}
