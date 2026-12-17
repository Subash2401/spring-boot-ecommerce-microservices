package com.subash.paymentservice.gateway;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

// In memory: after a restart a stuck payment resolves as FAILED
@Component
public class MockPaymentGateway implements PaymentGateway {

	private final Map<Long, Boolean> results = new ConcurrentHashMap<>();

	@Override
	public boolean charge(Long orderId, BigDecimal amount) {
		boolean success = Math.random() > 0.2;
		results.put(orderId, success);
		return success;
	}

	@Override
	public Optional<Boolean> findResult(Long orderId) {
		return Optional.ofNullable(results.get(orderId));
	}
}
