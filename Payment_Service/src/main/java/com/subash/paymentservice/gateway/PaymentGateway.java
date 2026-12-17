package com.subash.paymentservice.gateway;

import java.math.BigDecimal;
import java.util.Optional;

public interface PaymentGateway {

	boolean charge(Long orderId, BigDecimal amount);

	// empty = the gateway never received a charge
	Optional<Boolean> findResult(Long orderId);
}
