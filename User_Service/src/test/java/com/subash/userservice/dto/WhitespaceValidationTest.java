package com.subash.userservice.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

class WhitespaceValidationTest {

	private static ValidatorFactory factory;
	private static Validator validator;

	@BeforeAll
	static void createValidator() {
		factory = Validation.buildDefaultValidatorFactory();
		validator = factory.getValidator();
	}

	@AfterAll
	static void closeValidator() {
		factory.close();
	}

	@Test
	void register_validValues_pass() {
		assertThat(messages(register("John Smith", "john.smith", "secret123"))).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = { " John", "John ", "John  Smith", "John\tSmith", " " })
	void register_nameWithBadSpaces_isRejected(String name) {
		assertThat(messages(register(name, "john", "secret123"))).containsExactly(WhitespaceChecks.NAME_MESSAGE);
	}

	@Test
	void register_emptyName_isStillRequired() {
		assertThat(messages(register("", "john", "secret123"))).containsExactly("Name is required");
	}

	@ParameterizedTest
	@ValueSource(strings = { "bob smith", " bob", "bob ", "bob x" }) // the last one has a non-breaking space
	void register_usernameWithWhitespace_givesOnlyTheSpacesMessage(String username) {
		assertThat(messages(register("Bob", username, "secret123"))).containsExactly("Username can't contain spaces");
	}

	@Test
	void register_passwordWithSpaces_isRejected_forBothFields() {
		assertThat(messages(register("Bob", "bob", "secret 123")))
				.containsExactlyInAnyOrder("Password can't contain spaces", "Repeated password can't contain spaces");
	}

	@Test
	void register_passwordWithATrailingSpace_isRejected() {
		RegisterRequest request = register("Bob", "bob", "secret123");
		request.setPassword("secret123 ");
		assertThat(messages(request)).containsExactly("Password can't contain spaces");
	}

	@Test
	void login_validValues_pass() {
		assertThat(messages(login("Bob", "secret123"))).isEmpty();
	}

	@Test
	void login_usernameWithSpace_isRejected() {
		assertThat(messages(login("bob ", "secret123"))).containsExactly("Username can't contain spaces");
	}

	@Test
	void login_passwordWithSpace_isRejected() {
		assertThat(messages(login("bob", " secret123"))).containsExactly("Password can't contain spaces");
	}

	@Test
	void reset_recoveryCodeMayContainSpacesAndDashes() {
		assertThat(messages(reset("bob", "abcd efgh-JKMN-PQRS-TUVW", "newpass123"))).isEmpty();
	}

	@Test
	void reset_usernameWithTab_isRejected() {
		assertThat(messages(reset("bob\t", "ABCD-EFGH-JKMN-PQRS-TUVW", "newpass123")))
				.containsExactly("Username can't contain spaces");
	}

	@Test
	void reset_newPasswordWithSpaces_isRejected_forBothFields() {
		assertThat(messages(reset("bob", "ABCD-EFGH-JKMN-PQRS-TUVW", "new pass123")))
				.containsExactlyInAnyOrder("New password can't contain spaces", "Repeated password can't contain spaces");
	}

	@Test
	void normalize_onlyLowercases_andNeverTrims() {
		assertThat(UsernameRules.normalize("Bob.Smith")).isEqualTo("bob.smith");
		assertThat(UsernameRules.normalize(" Bob ")).isEqualTo(" bob ");
	}

	private static List<String> messages(Object request) {
		return validator.validate(request).stream().map(ConstraintViolation::getMessage).toList();
	}

	private static RegisterRequest register(String name, String username, String password) {
		RegisterRequest request = new RegisterRequest();
		request.setName(name);
		request.setUsername(username);
		request.setPassword(password);
		request.setConfirmPassword(password);
		return request;
	}

	private static LoginRequest login(String username, String password) {
		LoginRequest request = new LoginRequest();
		request.setUsername(username);
		request.setPassword(password);
		return request;
	}

	private static ResetPasswordRequest reset(String username, String code, String newPassword) {
		ResetPasswordRequest request = new ResetPasswordRequest();
		request.setUsername(username);
		request.setRecoveryCode(code);
		request.setNewPassword(newPassword);
		request.setConfirmPassword(newPassword);
		return request;
	}
}
