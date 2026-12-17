package com.subash.userservice.security;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.subash.userservice.config.SecurityConfig;
import com.subash.userservice.entity.User;
import com.subash.userservice.repository.UserRepository;

import jakarta.servlet.Filter;
import tools.jackson.databind.json.JsonMapper;

// A token stays valid for 30 minutes, even when its user is deleted in the meantime.
// Runs the real security filters; only the database (UserRepository) is a mock.
@SpringJUnitWebConfig({ SecurityConfig.class, JwtAuthFilter.class, JwtUtil.class, CustomUserDetailsService.class,
		CustomAuthenticationEntryPoint.class, CustomAccessDeniedHandler.class, DeletedUserTokenTest.JsonConfig.class })
@TestPropertySource(properties = { "jwt.secret=only-for-this-test-only-for-this-test", "jwt.expiration=60000" })
class DeletedUserTokenTest {

	private static final String USERNAME = "alice";

	static class JsonConfig {
		@Bean
		JsonMapper jsonMapper() {
			return JsonMapper.builder().build();
		}
	}

	@MockitoBean
	private UserRepository userRepository;

	@Autowired
	private JwtUtil jwtUtil;

	@Autowired
	private WebApplicationContext context;

	@Autowired
	private Filter springSecurityFilterChain;

	private MockMvc mockMvc;
	private User user;
	private String token;

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.webAppContextSetup(context).addFilters(springSecurityFilterChain).build();
		user = new User();
		user.setId(7L);
		user.setUsername(USERNAME);
		token = jwtUtil.generateToken(new CustomUserDetails(user));
	}

	@Test
	void deletedUser_gets401() throws Exception {
		when(userRepository.findByUsername(USERNAME)).thenReturn(Optional.empty());

		mockMvc.perform(get("/users/me").header("Authorization", "Bearer " + token))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status").value(401));
	}

	@Test
	void existingUser_passesTheSecurityFilters() throws Exception {
		when(userRepository.findByUsername(USERNAME)).thenReturn(Optional.of(user));

		// 404 because this test loads no controller: the request got past security
		mockMvc.perform(get("/users/me").header("Authorization", "Bearer " + token))
				.andExpect(status().isNotFound());
	}
}
