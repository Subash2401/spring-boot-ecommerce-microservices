package com.subash.notificationservice.kafka;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import com.subash.notificationservice.dto.PaymentEvent;
import com.subash.notificationservice.service.NotificationService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.json.JsonMapper;

@Component
@RequiredArgsConstructor
@Slf4j
public class PaymentEventConsumer {

	private final NotificationService notificationService;
	private final JsonMapper jsonMapper;

	@KafkaListener(topics = "${kafka.topic.payment-events}", groupId = "${spring.kafka.consumer.group-id}")
	public void consume(String message) {
		PaymentEvent event = jsonMapper.readValue(message, PaymentEvent.class);

		if (event.orderId() == null || event.userId() == null) {
			log.warn("Skipping PaymentEvent with missing ids: {}", message);
			return;
		}

		log.info("Received PaymentEvent for orderId: {}", event.orderId());

		String orderId = String.valueOf(event.orderId());
		String userId = String.valueOf(event.userId());

		if ("SUCCESS".equals(event.status())) {
			// Cancelled before payment: REFUNDED follows, so don't say it was placed
			if (notificationService.hasNotification(orderId, "ORDER_CANCELLED")) {
				log.info("Order {} already cancelled, skipping ORDER_PLACED", orderId);
				return;
			}
			notificationService.saveNotification(userId, orderId, "ORDER_PLACED",
					"Your order #" + orderId + " has been placed successfully. Amount paid: " + rupees(event.amount()));
		} else if ("FAILED".equals(event.status())) {
			notificationService.saveNotification(userId, orderId, "PAYMENT_FAILED",
					"Payment failed for order #" + orderId + ". Your order was not placed.");
		} else if ("REFUNDED".equals(event.status())) {
			notificationService.saveNotification(userId, orderId, "PAYMENT_REFUNDED",
					"Order #" + orderId + " was cancelled and your payment of " + rupees(event.amount()) + " has been refunded.");
		}
	}

	// New NumberFormat each time: it is not thread-safe
	private static String rupees(BigDecimal amount) {
		if (amount == null) {
			return "the full amount";
		}
		return NumberFormat.getCurrencyInstance(Locale.of("en", "IN")).format(amount);
	}
}
