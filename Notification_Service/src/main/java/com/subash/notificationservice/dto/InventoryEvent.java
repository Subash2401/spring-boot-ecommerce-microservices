package com.subash.notificationservice.dto;

public record InventoryEvent(Long orderId, Long userId, String status) {
}
