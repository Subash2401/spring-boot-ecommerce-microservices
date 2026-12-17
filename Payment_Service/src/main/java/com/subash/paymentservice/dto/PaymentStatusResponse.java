package com.subash.paymentservice.dto;

// One row of GET /payments/status (admin orders page): the payment status of one order
public record PaymentStatusResponse(Long orderId, String status) {
}
