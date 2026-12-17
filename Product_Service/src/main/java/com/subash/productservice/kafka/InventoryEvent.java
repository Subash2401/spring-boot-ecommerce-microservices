package com.subash.productservice.kafka;

import java.math.BigDecimal;

public record InventoryEvent(Long orderId, Long userId, BigDecimal totalAmount, String status, String reason) {
}
