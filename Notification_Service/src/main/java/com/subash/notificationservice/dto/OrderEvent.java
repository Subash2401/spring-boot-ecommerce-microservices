package com.subash.notificationservice.dto;

// Read from order-events. Only the fields this service needs; Jackson ignores the rest.
public record OrderEvent(Long orderId, Long userId, String status, String cancellationReason) {
}
