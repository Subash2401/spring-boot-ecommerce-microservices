package com.subash.apigateway.ratelimit;

import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.http.server.reactive.ServerHttpResponseDecorator;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;

import com.subash.apigateway.exception.ErrorResponse;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;

// RequestRateLimiter (429) and RequestSize (413) end with no body; write a JSON one
@Component
@RequiredArgsConstructor
public class ErrorBodyFilter implements WebFilter {

	private static final int TOO_MANY_REQUESTS = 429;
	private static final int CONTENT_TOO_LARGE = 413;

	private final JsonMapper jsonMapper;

	@Override
	public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
		ServerHttpResponse response = new ServerHttpResponseDecorator(exchange.getResponse()) {
			@Override
			public Mono<Void> setComplete() {
				String message = messageFor(getStatusCode());
				if (message == null) {
					return super.setComplete();
				}
				getHeaders().setContentType(MediaType.APPLICATION_JSON);
				byte[] body = jsonMapper.writeValueAsBytes(new ErrorResponse(getStatusCode().value(), message));
				return writeWith(Mono.just(bufferFactory().wrap(body)));
			}
		};
		return chain.filter(exchange.mutate().response(response).build());
	}

	private static String messageFor(HttpStatusCode status) {
		if (status == null) {
			return null;
		}
		return switch (status.value()) {
		case TOO_MANY_REQUESTS -> "Too many requests, please try again later";
		case CONTENT_TOO_LARGE -> "Request body is too large (maximum 1 MB)";
		default -> null;
		};
	}
}
