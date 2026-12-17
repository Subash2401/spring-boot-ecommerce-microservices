package com.subash.paymentservice.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.subash.paymentservice.dto.PaymentResponse;
import com.subash.paymentservice.dto.PaymentStatusResponse;
import com.subash.paymentservice.service.PaymentService;

import lombok.RequiredArgsConstructor;

@RestController
// Every endpoint needs a logged-in user (second layer behind the URL rules); ownership is checked in the service
@PreAuthorize("isAuthenticated()")
@RequestMapping("/payments")
@RequiredArgsConstructor
public class PaymentController {

	private final PaymentService paymentService;

	// Admin orders page: ?orderIds=1,2,3 (at most 50) -> [{orderId, status}]
	@PreAuthorize("hasRole('ADMIN')")
	@GetMapping("/status")
	public ResponseEntity<List<PaymentStatusResponse>> getStatuses(@RequestParam List<Long> orderIds) {
		return ResponseEntity.ok(paymentService.getStatusesForOrders(orderIds));
	}

	@GetMapping("/order/{orderId}")
	public ResponseEntity<PaymentResponse> getPaymentByOrderId(@PathVariable Long orderId,
			@AuthenticationPrincipal Long userId, Authentication authentication) {
		return ResponseEntity.ok(paymentService.getPaymentByOrderId(orderId, userId, isAdmin(authentication)));
	}

	// Only shoppers (ROLE_USER) pay; an admin gets 403
	@PreAuthorize("hasRole('USER')")
	@PostMapping("/order/{orderId}/pay")
	public ResponseEntity<PaymentResponse> pay(@PathVariable Long orderId, @AuthenticationPrincipal Long userId) {
		return ResponseEntity.ok(paymentService.pay(orderId, userId));
	}

	private boolean isAdmin(Authentication authentication) {
		return authentication.getAuthorities().stream()
				.anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN"));
	}
}
