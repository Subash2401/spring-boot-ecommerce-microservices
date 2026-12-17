package com.subash.paymentservice.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.json.JsonMapper;

// Contract tests: each consumer record must read the JSON that the producing service writes
// (extra fields are ignored), and the JSON this service publishes must not change.
class EventJsonTest {

	private final JsonMapper jsonMapper = JsonMapper.builder().build();

	@Test
	void readsInventoryEvent() {
		String json = """
				{"orderId":1,"userId":7,"totalAmount":350.50,"status":"RESERVED","reason":null}""";

		assertThat(jsonMapper.readValue(json, InventoryEvent.class)).isEqualTo(new InventoryEvent(1L, 7L, new BigDecimal("350.50"), "RESERVED"));
	}

	@Test
	void readsOrderEvent() {
		String json = """
				{"orderId":1,"userId":7,"totalAmount":100.00,"status":"CANCELLED","items":[{"productId":"p1","quantity":3}],"cancellationReason":"USER_CANCELLED"}""";

		assertThat(jsonMapper.readValue(json, OrderEvent.class)).isEqualTo(new OrderEvent(1L, 7L, new BigDecimal("100.00"), "CANCELLED"));
	}

	@Test
	void paymentEventJsonIsUnchanged() { // other services read this JSON
		PaymentEvent event = new PaymentEvent(1L, 7L, new BigDecimal("100.00"), "SUCCESS", "tx-1");

		assertThat(jsonMapper.readTree(jsonMapper.writeValueAsString(event))).isEqualTo(jsonMapper.readTree("""
				{"orderId":1,"userId":7,"amount":100.00,"status":"SUCCESS","transactionId":"tx-1"}"""));
	}
}
