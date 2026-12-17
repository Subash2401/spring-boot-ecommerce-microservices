package com.subash.paymentservice.dto;

import java.math.BigDecimal;

// Read from inventory-events. Only the fields this service needs; Jackson ignores the rest.
public record InventoryEvent(Long orderId, Long userId, BigDecimal totalAmount, String status) {
}
