package com.subash.eurekaserver.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;

// Without a login anyone could register a fake instance and receive traffic
@Configuration
@EnableWebSecurity
public class SecurityConfig {

	@Bean
	public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
		http
		// Eureka clients are not browsers and send no CSRF token
		.csrf(csrf -> csrf.ignoringRequestMatchers("/eureka/**"))
		.authorizeHttpRequests(auth -> auth.requestMatchers("/actuator/health", "/error").permitAll()
				.anyRequest().authenticated())
		.httpBasic(Customizer.withDefaults());
		return http.build();
	}
}
