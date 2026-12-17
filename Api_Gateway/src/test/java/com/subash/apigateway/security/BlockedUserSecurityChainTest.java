package com.subash.apigateway.security;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.convert.support.DefaultConversionService;
import org.springframework.core.env.MapPropertySource;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.server.WebFilterChainProxy;
import org.springframework.test.web.reactive.server.WebTestClient;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;

// Real chain from SecurityConfig, fake Redis: catches the getPrincipal() bug
class BlockedUserSecurityChainTest {

	private static final String SECRET = "test-secret-at-least-32-bytes-long-for-hs256!";
	private static final Set<String> REDIS_KEYS = Set.of("blocked-user:2"); // user 2 was deleted

	private AnnotationConfigApplicationContext context;
	private WebTestClient client;

	@BeforeEach
	void startSecurityChain() {
		ReactiveStringRedisTemplate redis = mock(ReactiveStringRedisTemplate.class);
		when(redis.hasKey(anyString()))
				.thenAnswer(call -> Mono.just(REDIS_KEYS.contains(call.getArgument(0, String.class))));

		context = new AnnotationConfigApplicationContext();
		context.getBeanFactory().setConversionService(new DefaultConversionService());
		context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test",
				Map.of("jwt.secret", SECRET, "app.cors.allowed-origins", "")));
		context.registerBean(JsonMapper.class, () -> JsonMapper.builder().build());
		context.registerBean(ReactiveStringRedisTemplate.class, () -> redis);
		context.register(JsonAuthenticationEntryPoint.class, SecurityConfig.class);
		context.refresh();

		client = WebTestClient.bindToWebHandler(exchange -> {
			exchange.getResponse().setStatusCode(HttpStatus.OK);
			return exchange.getResponse().setComplete();
		}).webFilter(context.getBean(WebFilterChainProxy.class)).build();
	}

	@AfterEach
	void stop() {
		context.close();
	}

	@Test
	void deletedUser_cannotPlaceAnOrder() {
		client.post().uri("/orders").header("Authorization", "Bearer " + tokenFor(2L, "bob"))
				.exchange().expectStatus().isUnauthorized();
	}

	@Test
	void deletedUser_cannotPay() {
		client.post().uri("/payments/order/5/pay").header("Authorization", "Bearer " + tokenFor(2L, "bob"))
				.exchange().expectStatus().isUnauthorized();
	}

	@Test
	void existingUser_placesAnOrder() {
		client.post().uri("/orders").header("Authorization", "Bearer " + tokenFor(3L, "carol"))
				.exchange().expectStatus().isOk();
	}

	@Test
	void openPath_withoutToken_stillWorks() {
		client.get().uri("/products").exchange().expectStatus().isOk();
	}

	private static String tokenFor(Long userId, String username) {
		JWTClaimsSet claims = new JWTClaimsSet.Builder().subject(username).claim("userId", userId)
				.claim("roles", List.of("ROLE_USER"))
				.issueTime(new Date()).expirationTime(new Date(System.currentTimeMillis() + 30 * 60 * 1000)).build();
		SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
		try {
			jwt.sign(new MACSigner(SECRET.getBytes(StandardCharsets.UTF_8)));
		} catch (JOSEException e) {
			throw new IllegalStateException(e);
		}
		return jwt.serialize();
	}
}
