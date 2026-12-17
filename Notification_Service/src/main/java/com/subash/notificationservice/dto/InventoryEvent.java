package com.subash.notificationservice.dto;

// Read from inventory-events. Only the fields this service needs; Jackson ignores the rest.
public record InventoryEvent(Long orderId, Long userId, String status) {
}
