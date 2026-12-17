package com.subash.apigateway.security;

import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

// Not a @Component: WebFlux would also run it outside the security chain. Fails open like the rate limiter
@RequiredArgsConstructor
@Slf4j
public class BlockedUserFilter implements WebFilter {

	// Same key as User Service's UserBlockList
	static final String KEY_PREFIX = "blocked-user:";

	private final ReactiveStringRedisTemplate redis;
	private final JsonAuthenticationEntryPoint entryPoint;

	// Not exchange.getPrincipal(): that is only filled in further down the chain
	@Override
	public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
		return ReactiveSecurityContextHolder.getContext()
				.map(SecurityContext::getAuthentication)
				.filter(JwtAuthenticationToken.class::isInstance)
				.map(authentication -> ((JwtAuthenticationToken) authentication).getToken().getClaims().get("userId"))
				.flatMap(userId -> isBlocked(userId))
				.defaultIfEmpty(false)
				.flatMap(blocked -> blocked ? refuse(exchange) : chain.filter(exchange));
	}

	private Mono<Boolean> isBlocked(Object userId) {
		return redis.hasKey(KEY_PREFIX + userId)
				.onErrorResume(error -> {
					log.error("Could not read the user block list (Redis); request let through", error);
					return Mono.just(false);
				});
	}

	// The same 401 as an expired token
	private Mono<Void> refuse(ServerWebExchange exchange) {
		return entryPoint.commence(exchange, new InvalidBearerTokenException("This account was deleted"));
	}
}
