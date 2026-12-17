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

// The block list through the REAL security chain from SecurityConfig: the real JWT check
// (HS256 signature, expiry), then BlockedUserFilter at its real place in the chain.
// Only Redis is faked (it "contains" exactly the key blocked-user:2), and the services behind
// the gateway are replaced by a handler that answers 200.
//
// This is the test that would have caught the production bug: the filter read the user from
// exchange.getPrincipal(), which is still empty at that point of the chain, so it never
// asked Redis and let every deleted user through.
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

		// A small Spring context with only the security beans (no routes, no Config Server)
		context = new AnnotationConfigApplicationContext();
		context.getBeanFactory().setConversionService(new DefaultConversionService());
		context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test",
				Map.of("jwt.secret", SECRET, "app.cors.allowed-origins", "")));
		context.registerBean(JsonMapper.class, () -> JsonMapper.builder().build());
		context.registerBean(ReactiveStringRedisTemplate.class, () -> redis);
		context.register(JsonAuthenticationEntryPoint.class, SecurityConfig.class);
		context.refresh();

		// Every request that gets through security reaches this "service" and gets 200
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
	void existingUser_placesAnOrder() { // user 3 is not on the list
		client.post().uri("/orders").header("Authorization", "Bearer " + tokenFor(3L, "carol"))
				.exchange().expectStatus().isOk();
	}

	@Test
	void openPath_withoutToken_stillWorks() {
		client.get().uri("/products").exchange().expectStatus().isOk();
	}

	// A token like the one User Service issues: sub = username, userId, roles, 30 minutes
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
