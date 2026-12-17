package com.subash.apigateway.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilterChain;

import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;

// The block list check for deleted users. No Spring, no Redis: Mockito fakes the template,
// and MockServerWebExchange is a request that never leaves the test.
@ExtendWith(MockitoExtension.class)
class BlockedUserFilterTest {

	@Mock
	private ReactiveStringRedisTemplate redis;

	// Set to true when the request is passed on to the rest of the chain (the route)
	private final AtomicBoolean passedOn = new AtomicBoolean(false);
	private final WebFilterChain chain = exchange -> {
		passedOn.set(true);
		return Mono.empty();
	};

	@Test
	void deletedUser_gets401_andTheRequestStopsHere() {
		when(redis.hasKey("blocked-user:7")).thenReturn(Mono.just(true));
		ServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/orders/me"));

		runAsUser(7L, exchange);

		assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
		assertThat(passedOn).isFalse();
	}

	@Test
	void existingUser_passes() {
		when(redis.hasKey("blocked-user:7")).thenReturn(Mono.just(false));

		runAsUser(7L, MockServerWebExchange.from(MockServerHttpRequest.get("/orders/me")));

		assertThat(passedOn).isTrue();
	}

	@Test
	void requestWithoutToken_passes_withoutAskingRedis() { // open paths such as GET /products
		ServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/products"));

		filter().filter(exchange, chain).block();

		assertThat(passedOn).isTrue();
		verifyNoInteractions(redis);
	}

	@Test
	void redisDown_requestIsLetThrough() {
		when(redis.hasKey(anyString())).thenReturn(Mono.error(new RedisConnectionFailureException("down")));

		runAsUser(7L, MockServerWebExchange.from(MockServerHttpRequest.get("/orders/me")));

		assertThat(passedOn).isTrue();
	}

	private BlockedUserFilter filter() {
		return new BlockedUserFilter(redis, new JsonAuthenticationEntryPoint(JsonMapper.builder().build()));
	}

	// Runs the filter the way the real chain does after a passed JWT check: the decoded token
	// is in Spring Security's reactive context (ReactiveSecurityContextHolder), NOT on
	// exchange.getPrincipal() (that is still empty at this point; see BlockedUserSecurityChainTest)
	private void runAsUser(Long userId, ServerWebExchange exchange) {
		Jwt jwt = Jwt.withTokenValue("token").header("alg", "HS256").subject("alice").claim("userId", userId).build();
		filter().filter(exchange, chain)
				.contextWrite(ReactiveSecurityContextHolder.withAuthentication(new JwtAuthenticationToken(jwt)))
				.block();
	}
}
