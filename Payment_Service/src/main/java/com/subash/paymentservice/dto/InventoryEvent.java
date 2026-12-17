package com.subash.paymentservice.dto;

import java.math.BigDecimal;

public record InventoryEvent(Long orderId, Long userId, BigDecimal totalAmount, String status) {
}
