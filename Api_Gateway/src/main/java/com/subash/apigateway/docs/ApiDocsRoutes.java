package com.subash.apigateway.docs;

import java.util.List;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;

// "/api-docs/...", not "/v3/api-docs/...": avoids a clash with the gateway's own springdoc paths
@Configuration
public class ApiDocsRoutes {

	private static final List<String> SERVICES = List.of("user-service", "product-service", "order-service",
			"payment-service", "notification-service");

	@Bean
	public RouteLocator apiDocsRouteLocator(RouteLocatorBuilder builder) {
		RouteLocatorBuilder.Builder routes = builder.routes();
		for (String service : SERVICES) {
			routes.route("api-docs-" + service, route -> route.method(HttpMethod.GET).and()
					.path("/api-docs/" + service)
					.filters(filter -> filter.setPath("/v3/api-docs"))
					.uri("lb://" + service));
		}
		return routes.build();
	}
}
