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

// Refuses the access tokens of DELETED users.
//
// An access token stays valid for up to 30 minutes, and the services behind the gateway only
// check its signature. When an admin deletes a user, User Service writes "blocked-user:<userId>"
// into this Redis (it expires when the last such token would have). This filter runs right
// after the JWT check: a token whose userId is on that list gets the normal 401 JSON answer.
//
// If Redis cannot be reached, the request is let through and an ERROR is logged. That is the
// same choice the rate limiter makes, and deleting a user is refused while Redis is down.
//
// Not a @Component on purpose: WebFlux would then also run every WebFilter bean a second time
// outside the security chain. SecurityConfig creates it and adds it to the chain.
@RequiredArgsConstructor
@Slf4j
public class BlockedUserFilter implements WebFilter {

	// The same key as in User Service (service/UserBlockList): "blocked-user:<userId>"
	static final String KEY_PREFIX = "blocked-user:";

	private final ReactiveStringRedisTemplate redis;
	private final JsonAuthenticationEntryPoint entryPoint;

	// Where the logged-in user comes from: the JWT check stores it in Spring Security's reactive
	// context (ReactiveSecurityContextHolder). NOT exchange.getPrincipal(): Spring Security fills
	// that in only further down the chain, so at this point it is always empty (that was a bug:
	// every request looked like "no token" and was let through without asking Redis).
	@Override
	public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
		return ReactiveSecurityContextHolder.getContext()
				.map(SecurityContext::getAuthentication)
				// Only requests with a valid JWT have a JwtAuthenticationToken; open paths have none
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

	// The same 401 as an expired token: {"status":401,"message":"Invalid or expired token"}
	// with "WWW-Authenticate: Bearer error="invalid_token"" (InvalidBearerTokenException
	// carries that error code; JsonAuthenticationEntryPoint writes the answer)
	private Mono<Void> refuse(ServerWebExchange exchange) {
		return entryPoint.commence(exchange, new InvalidBearerTokenException("This account was deleted"));
	}
}
