package com.subash.productservice.kafka;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import com.subash.productservice.service.InventoryService;

import lombok.RequiredArgsConstructor;
import tools.jackson.databind.json.JsonMapper;

@Component
@RequiredArgsConstructor
public class PaymentEventConsumer {

	private final InventoryService inventoryService;
	private final JsonMapper jsonMapper;

	@KafkaListener(topics = "${kafka.topic.payment-events}", groupId = "${spring.kafka.consumer.group-id}")
	public void consume(String message) {
		PaymentEvent event = jsonMapper.readValue(message, PaymentEvent.class);
		switch (String.valueOf(event.status())) {
		// Holds stay, marked paid, in case of a refund
		case "SUCCESS" -> inventoryService.confirmForOrder(event.orderId());
		// Releasing twice is a no-op
		case "FAILED", "EXPIRED" -> inventoryService.releaseForOrder(event.orderId());
		// REFUNDED: the CANCELLED event gives the stock back
		default -> {
		}
		}
	}
}
