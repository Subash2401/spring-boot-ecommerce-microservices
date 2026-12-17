package com.subash.apigateway.ratelimit;

import java.net.InetSocketAddress;

import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import reactor.core.publisher.Mono;

@Configuration
public class RateLimitConfig {

	@Primary
	@Bean
	public KeyResolver ipKeyResolver() {
		return exchange -> Mono.just(clientIp(exchange.getRequest().getRemoteAddress()));
	}

	// Own key, so the strict auth limit gets its own Redis bucket
	@Bean
	public KeyResolver authKeyResolver() {
		return exchange -> Mono.just("auth:" + clientIp(exchange.getRequest().getRemoteAddress()));
	}

	private static String clientIp(InetSocketAddress address) {
		// An empty key would make the rate limiter reject the request
		if (address == null || address.getAddress() == null) {
			return "unknown";
		}
		return address.getAddress().getHostAddress();
	}
}
