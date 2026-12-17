package com.subash.paymentservice.service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.subash.paymentservice.dto.InventoryEvent;
import com.subash.paymentservice.dto.OrderEvent;
import com.subash.paymentservice.dto.PaymentEvent;
import com.subash.paymentservice.dto.PaymentResponse;
import com.subash.paymentservice.dto.PaymentStatusResponse;
import com.subash.paymentservice.exception.BadRequestException;
import com.subash.paymentservice.exception.PaymentNotFoundException;
import com.subash.paymentservice.exception.PaymentNotPayableException;
import com.subash.paymentservice.gateway.PaymentGateway;
import com.subash.paymentservice.model.Payment;
import com.subash.paymentservice.model.PaymentStatus;
import com.subash.paymentservice.repository.PaymentRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentService {

	// The largest page size of the other services
	private static final int MAX_IDS = 50;

	private final PaymentRepository paymentRepository;
	private final ApplicationEventPublisher eventPublisher;
	private final TransactionTemplate transactionTemplate;
	private final PaymentGateway paymentGateway;

	@Value("${payment.window-minutes:15}")
	private long paymentWindowMinutes;

	// No @Transactional: a duplicate order_id must be catchable, not rollback-only
	public void createPendingPayment(InventoryEvent event) {
		if (paymentRepository.findByOrderId(event.orderId()).isPresent()) {
			log.info("Payment for order {} already exists, skipping", event.orderId());
			return;
		}
		Payment payment = Payment.builder().orderId(event.orderId()).userId(event.userId())
				.amount(event.totalAmount()).status(PaymentStatus.PENDING).build();
		try {
			paymentRepository.save(payment);
		} catch (DataIntegrityViolationException e) {
			log.info("Payment for order {} already exists, skipping", event.orderId());
			return;
		}
		log.info("Pending payment created for orderId: {}", event.orderId());
	}

	// Claim (@Version, so a double click never charges twice), charge outside a transaction, then record; PaymentRecoveryJob finishes a crash
	public PaymentResponse pay(Long orderId, Long userId) {
		Payment claimed;
		try {
			claimed = transactionTemplate.execute(status -> claim(orderId, userId));
		} catch (OptimisticLockingFailureException e) {
			throw new PaymentNotPayableException(orderId, "it is already being processed");
		}

		boolean success = paymentGateway.charge(orderId, claimed.getAmount());

		try {
			return mapToResponse(completePayment(claimed.getId(), success));
		} catch (OptimisticLockingFailureException e) {
			return mapToResponse(paymentRepository.findById(claimed.getId()).orElseThrow());
		}
	}

	private Payment claim(Long orderId, Long userId) {
		Payment payment = paymentRepository.findByOrderId(orderId).filter(p -> p.getUserId().equals(userId))
				.orElseThrow(() -> new PaymentNotFoundException("Payment not found for order: " + orderId));

		if (payment.getStatus() != PaymentStatus.PENDING) {
			throw new PaymentNotPayableException(orderId);
		}
		if (payment.getCreatedAt().isBefore(LocalDateTime.now().minusMinutes(paymentWindowMinutes))) {
			throw new PaymentNotPayableException(orderId, "the payment window has expired");
		}
		payment.setStatus(PaymentStatus.PROCESSING);
		// Flush now, so a lost race fails here instead of at commit
		return paymentRepository.saveAndFlush(payment);
	}

	public Payment completePayment(Long paymentId, boolean success) {
		return transactionTemplate.execute(status -> {
			Payment payment = paymentRepository.findById(paymentId).orElseThrow();
			if (payment.getStatus() != PaymentStatus.PROCESSING) {
				log.info("Payment {} is already {}, not changing it", paymentId, payment.getStatus());
				return payment;
			}
			if (success && payment.isOrderCancelled()) {
				payment.setStatus(PaymentStatus.REFUNDED);
				log.warn("Payment for cancelled order {} succeeded; refunded", payment.getOrderId());
			} else {
				payment.setStatus(success ? PaymentStatus.SUCCESS : PaymentStatus.FAILED);
			}
			payment.setTransactionId(success ? UUID.randomUUID().toString() : null);
			paymentRepository.save(payment);
			log.info("Payment {} for orderId: {}", payment.getStatus(), payment.getOrderId());
			publish(payment);
			return payment;
		});
	}

	public void expirePayment(Long paymentId) {
		transactionTemplate.executeWithoutResult(status -> {
			Payment payment = paymentRepository.findById(paymentId).orElseThrow();
			if (payment.getStatus() != PaymentStatus.PENDING) {
				return;
			}
			payment.setStatus(PaymentStatus.EXPIRED);
			paymentRepository.save(payment);
			log.info("Payment for order {} expired", payment.getOrderId());
			publish(payment);
		});
	}

	private void publish(Payment payment) {
		eventPublisher.publishEvent(new PaymentEvent(payment.getOrderId(), payment.getUserId(), payment.getAmount(),
				payment.getStatus().name(), payment.getTransactionId()));
	}

	// No @Transactional, same reason as createPendingPayment
	public void handleCancellation(OrderEvent event) {
		Optional<Payment> existing = paymentRepository.findByOrderId(event.orderId());

		// Save a CANCELLED payment, so a late RESERVED event skips this order
		if (existing.isEmpty()) {
			Payment payment = Payment.builder().orderId(event.orderId()).userId(event.userId())
					.amount(event.totalAmount()).status(PaymentStatus.CANCELLED).build();
			try {
				paymentRepository.save(payment);
				log.info("Order {} cancelled before payment was created, saved CANCELLED payment", event.orderId());
				return;
			} catch (DataIntegrityViolationException e) {
				log.info("Payment for order {} already exists, re-reading it", event.orderId());
				existing = paymentRepository.findByOrderId(event.orderId());
				if (existing.isEmpty()) {
					return;
				}
			}
		}

		Long paymentId = existing.get().getId();
		transactionTemplate.executeWithoutResult(status -> {
			Payment payment = paymentRepository.findById(paymentId).orElseThrow();
			switch (payment.getStatus()) {
			case PENDING -> {
				payment.setStatus(PaymentStatus.FAILED);
				log.info("Pending payment cancelled for orderId: {}", event.orderId());
			}
			case PROCESSING -> {
				payment.setOrderCancelled(true);
				log.info("Order {} cancelled while its payment is processing", event.orderId());
			}
			case SUCCESS -> {
				// Only when the cancel came before Order learned about the payment
				payment.setStatus(PaymentStatus.REFUNDED);
				log.warn("Order {} was cancelled after payment succeeded; refunded", event.orderId());
				publish(payment);
			}
			default -> {
				log.info("Payment for order {} is {}, nothing to cancel", event.orderId(), payment.getStatus());
				return;
			}
			}
			// @Version: a concurrent pay() makes this fail and Kafka retries
			paymentRepository.save(payment);
		});
	}

	// Same 404 as a missing payment, so its existence is not revealed
	public PaymentResponse getPaymentByOrderId(Long orderId, Long userId, boolean isAdmin) {
		Payment payment = paymentRepository.findByOrderId(orderId).filter(p -> isAdmin || p.getUserId().equals(userId))
				.orElseThrow(() -> new PaymentNotFoundException("Payment not found for order: " + orderId));
		return mapToResponse(payment);
	}

	public List<PaymentStatusResponse> getStatusesForOrders(List<Long> orderIds) {
		if (orderIds.size() > MAX_IDS) {
			throw new BadRequestException("At most " + MAX_IDS + " order ids");
		}
		return paymentRepository.findByOrderIdIn(orderIds).stream()
				.map(payment -> new PaymentStatusResponse(payment.getOrderId(), payment.getStatus().name())).toList();
	}

	private PaymentResponse mapToResponse(Payment payment) {
		return PaymentResponse.builder().id(payment.getId()).userId(payment.getUserId()).orderId(payment.getOrderId())
				.amount(payment.getAmount()).status(payment.getStatus().name())
				.transactionId(payment.getTransactionId()).createdAt(payment.getCreatedAt())
				.expiresAt(payment.getCreatedAt() == null ? null
						: payment.getCreatedAt().plusMinutes(paymentWindowMinutes).toInstant(ZoneOffset.UTC))
				.build();
	}

}
