package com.subash.orderservice.kafka;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.json.JsonMapper;

// Contract tests: each consumer record must read the JSON that the producing service writes
// (extra fields are ignored), and the JSON this service publishes must not change.
class EventJsonTest {

	private final JsonMapper jsonMapper = JsonMapper.builder().build();

	@Test
	void readsInventoryEvent() {
		String json = """
				{"orderId":1,"userId":7,"totalAmount":100.00,"status":"REJECTED","reason":"OUT_OF_STOCK"}""";

		assertThat(jsonMapper.readValue(json, InventoryEvent.class)).isEqualTo(new InventoryEvent(1L, "REJECTED"));
	}

	@Test
	void readsPaymentEvent() {
		String json = """
				{"orderId":1,"userId":7,"amount":100.00,"status":"SUCCESS","transactionId":"tx-1"}""";

		assertThat(jsonMapper.readValue(json, PaymentEvent.class)).isEqualTo(new PaymentEvent(1L, 7L, "SUCCESS"));
	}

	@Test
	void orderEventJsonIsUnchanged() { // other services read this JSON
		OrderEvent event = new OrderEvent(1L, 7L, new BigDecimal("100.00"), "CANCELLED",
				List.of(new OrderEventItem("p1", 3)), "USER_CANCELLED");

		assertThat(jsonMapper.readTree(jsonMapper.writeValueAsString(event))).isEqualTo(jsonMapper.readTree("""
				{"orderId":1,"userId":7,"totalAmount":100.00,"status":"CANCELLED","items":[{"productId":"p1","quantity":3}],"cancellationReason":"USER_CANCELLED"}"""));
	}
}
