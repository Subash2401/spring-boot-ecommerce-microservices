package com.subash.orderservice.client;

import java.util.function.Supplier;

import org.springframework.stereotype.Component;

import com.subash.orderservice.dto.ProductResponse;
import com.subash.orderservice.exception.ProductNotFoundException;
import com.subash.orderservice.exception.ProductServiceUnavailableException;

import feign.FeignException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.retry.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

// retry( circuitBreaker( feign ) ); an open breaker fails at once and is not retried
@Component
@RequiredArgsConstructor
@Slf4j
public class ResilientProductClient {

	private final ProductServiceClient productServiceClient;
	private final CircuitBreaker productServiceCircuitBreaker;
	private final Retry productServiceRetry;

	public ProductResponse getProduct(String productId) {
		Supplier<ProductResponse> call = () -> productServiceClient.getProductById(productId);
		Supplier<ProductResponse> guarded = CircuitBreaker.decorateSupplier(productServiceCircuitBreaker, call);
		Supplier<ProductResponse> withRetry = Retry.decorateSupplier(productServiceRetry, guarded);
		try {
			return withRetry.get();
		} catch (FeignException.NotFound e) {
			throw new ProductNotFoundException(productId);
		} catch (CallNotPermittedException e) {
			log.warn("Product service circuit breaker is open, not calling it for product {}", productId);
			throw new ProductServiceUnavailableException();
		} catch (FeignException e) {
			log.warn("Product service call failed for product {}: {}", productId, e.getMessage());
			throw new ProductServiceUnavailableException();
		}
	}
}
