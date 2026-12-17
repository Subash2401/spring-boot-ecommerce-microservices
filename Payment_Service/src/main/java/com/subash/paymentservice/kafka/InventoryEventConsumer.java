package com.subash.paymentservice.kafka;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import com.subash.paymentservice.dto.InventoryEvent;
import com.subash.paymentservice.service.PaymentService;

import lombok.RequiredArgsConstructor;
import tools.jackson.databind.json.JsonMapper;

@Component
@RequiredArgsConstructor
public class InventoryEventConsumer {

	private final PaymentService paymentService;
	private final JsonMapper jsonMapper;

	@KafkaListener(topics = "${kafka.topic.inventory-events}", groupId = "${spring.kafka.consumer.group-id}")
	public void consume(String message) {
		// Unreadable JSON throws JacksonException; KafkaErrorConfig sends it to the DLT without retries
		InventoryEvent event = jsonMapper.readValue(message, InventoryEvent.class);
		if ("RESERVED".equals(event.status())) {
			paymentService.createPendingPayment(event);
		}
	}
}
