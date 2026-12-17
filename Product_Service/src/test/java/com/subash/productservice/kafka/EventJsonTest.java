package com.subash.productservice.kafka;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.json.JsonMapper;

// Contract tests: each consumer record must read the JSON that the producing service writes
// (extra fields are ignored), and the JSON this service publishes must not change.
class EventJsonTest {

	private final JsonMapper jsonMapper = JsonMapper.builder().build();

	@Test
	void readsOrderEvent() {
		String json = """
				{"orderId":1,"userId":7,"totalAmount":350.50,"status":"PENDING","items":[{"productId":"p1","quantity":3}],"cancellationReason":null}""";

		OrderEvent event = jsonMapper.readValue(json, OrderEvent.class);

		assertThat(event.orderId()).isEqualTo(1L);
		assertThat(event.status()).isEqualTo("PENDING");
		assertThat(event.items()).hasSize(1);
		assertThat(event.items().get(0).getProductId()).isEqualTo("p1");
		assertThat(event.items().get(0).getQuantity()).isEqualTo(3);
	}

	@Test
	void readsPaymentEvent() {
		String json = """
				{"orderId":1,"userId":7,"amount":100.00,"status":"SUCCESS","transactionId":"tx-1"}""";

		assertThat(jsonMapper.readValue(json, PaymentEvent.class)).isEqualTo(new PaymentEvent(1L, "SUCCESS"));
	}

	@Test
	void inventoryEventJsonIsUnchanged() { // other services read this JSON
		InventoryEvent event = new InventoryEvent(1L, 7L, new BigDecimal("100.00"), "REJECTED", "OUT_OF_STOCK");

		assertThat(jsonMapper.readTree(jsonMapper.writeValueAsString(event))).isEqualTo(jsonMapper.readTree("""
				{"orderId":1,"userId":7,"totalAmount":100.00,"status":"REJECTED","reason":"OUT_OF_STOCK"}"""));
	}
}
