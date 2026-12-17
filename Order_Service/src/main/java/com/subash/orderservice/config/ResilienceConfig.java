package com.subash.orderservice.config;

import java.time.Duration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import feign.FeignException;
import feign.RetryableException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import lombok.extern.slf4j.Slf4j;

// Retry only temporary failures; a 404 is an answer. Breaker: 10 calls, >= 5 and 50% failed -> open 30 s
@Configuration
@Slf4j
public class ResilienceConfig {

	public static final String PRODUCT_SERVICE = "product-service";

	@Bean
	public Retry productServiceRetry() {
		RetryConfig config = RetryConfig.custom()
				.maxAttempts(3)
				.waitDuration(Duration.ofMillis(300))
				.retryOnException(ResilienceConfig::isTemporaryFailure)
				.build();
		return Retry.of(PRODUCT_SERVICE, config);
	}

	@Bean
	public CircuitBreaker productServiceCircuitBreaker() {
		CircuitBreakerConfig config = CircuitBreakerConfig.custom()
				.slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
				.slidingWindowSize(10)
				.minimumNumberOfCalls(5)
				.failureRateThreshold(50)
				.waitDurationInOpenState(Duration.ofSeconds(30))
				.permittedNumberOfCallsInHalfOpenState(3)
				.recordException(ResilienceConfig::isTemporaryFailure)
				.build();
		CircuitBreaker circuitBreaker = CircuitBreaker.of(PRODUCT_SERVICE, config);
		circuitBreaker.getEventPublisher().onStateTransition(
				event -> log.warn("Circuit breaker {}: {}", PRODUCT_SERVICE, event.getStateTransition()));
		return circuitBreaker;
	}

	static boolean isTemporaryFailure(Throwable error) {
		if (error instanceof RetryableException) {
			return true;
		}
		return error instanceof FeignException feignError && feignError.status() >= 500;
	}
}
