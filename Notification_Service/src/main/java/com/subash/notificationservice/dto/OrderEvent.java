package com.subash.notificationservice.dto;

public record OrderEvent(Long orderId, Long userId, String status, String cancellationReason) {
}
