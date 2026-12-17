package com.subash.paymentservice.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.LongStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.subash.paymentservice.dto.OrderEvent;
import com.subash.paymentservice.dto.PaymentEvent;
import com.subash.paymentservice.dto.PaymentResponse;
import com.subash.paymentservice.dto.PaymentStatusResponse;
import com.subash.paymentservice.exception.BadRequestException;
import com.subash.paymentservice.exception.PaymentNotFoundException;
import com.subash.paymentservice.exception.PaymentNotPayableException;
import com.subash.paymentservice.gateway.PaymentGateway;
import com.subash.paymentservice.model.Payment;
import com.subash.paymentservice.model.PaymentStatus;
import com.subash.paymentservice.repository.PaymentRepository;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

	private static final Long ORDER_ID = 10L;
	private static final Long USER_ID = 7L;

	@Mock
	private PaymentRepository paymentRepository;
	@Mock
	private ApplicationEventPublisher eventPublisher;
	@Mock
	private PaymentGateway paymentGateway;
	@Mock
	private PlatformTransactionManager transactionManager;

	private PaymentService paymentService;

	@BeforeEach
	void setUp() {
		TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
		paymentService = new PaymentService(paymentRepository, eventPublisher, transactionTemplate, paymentGateway);
		ReflectionTestUtils.setField(paymentService, "paymentWindowMinutes", 15L);
	}

	@Test
	void pay_pendingPayment_isChargedOnce_andSucceeds() {
		Payment payment = payment(PaymentStatus.PENDING, LocalDateTime.now());
		when(paymentRepository.findByOrderId(ORDER_ID)).thenReturn(Optional.of(payment));
		when(paymentRepository.saveAndFlush(payment)).thenReturn(payment);
		when(paymentGateway.charge(ORDER_ID, payment.getAmount())).thenReturn(true);
		when(paymentRepository.findById(payment.getId())).thenReturn(Optional.of(payment));

		PaymentResponse response = paymentService.pay(ORDER_ID, USER_ID);

		assertThat(response.getStatus()).isEqualTo("SUCCESS");
		assertThat(response.getTransactionId()).isNotBlank();
		verify(paymentGateway, times(1)).charge(ORDER_ID, payment.getAmount());
		assertThat(publishedEvent().status()).isEqualTo("SUCCESS");
	}

	@Test
	void pay_whenAlreadyProcessing_isRefused_andNeverChargedTwice() {
		Payment payment = payment(PaymentStatus.PROCESSING, LocalDateTime.now());
		when(paymentRepository.findByOrderId(ORDER_ID)).thenReturn(Optional.of(payment));

		assertThatThrownBy(() -> paymentService.pay(ORDER_ID, USER_ID)).isInstanceOf(PaymentNotPayableException.class);
		verifyNoInteractions(paymentGateway);
	}

	@Test
	void pay_twoRequestsAtOnce_theLoserIsRefused() {
		// Both read PENDING; @Version lets only the first save win
		Payment payment = payment(PaymentStatus.PENDING, LocalDateTime.now());
		when(paymentRepository.findByOrderId(ORDER_ID)).thenReturn(Optional.of(payment));
		when(paymentRepository.saveAndFlush(payment))
				.thenThrow(new ObjectOptimisticLockingFailureException(Payment.class, payment.getId()));

		assertThatThrownBy(() -> paymentService.pay(ORDER_ID, USER_ID)).isInstanceOf(PaymentNotPayableException.class)
				.hasMessageContaining("already being processed");
		verifyNoInteractions(paymentGateway);
	}

	@Test
	void pay_afterThe15MinuteWindow_isRefused() {
		Payment payment = payment(PaymentStatus.PENDING, LocalDateTime.now().minusMinutes(16));
		when(paymentRepository.findByOrderId(ORDER_ID)).thenReturn(Optional.of(payment));

		assertThatThrownBy(() -> paymentService.pay(ORDER_ID, USER_ID)).isInstanceOf(PaymentNotPayableException.class)
				.hasMessageContaining("expired");
		verifyNoInteractions(paymentGateway);
	}

	@Test
	void pay_someoneElsesPayment_looksLikeAMissingPayment() {
		Payment payment = payment(PaymentStatus.PENDING, LocalDateTime.now());
		payment.setUserId(99L);
		when(paymentRepository.findByOrderId(ORDER_ID)).thenReturn(Optional.of(payment));

		assertThatThrownBy(() -> paymentService.pay(ORDER_ID, USER_ID)).isInstanceOf(PaymentNotFoundException.class);
		verifyNoInteractions(paymentGateway);
	}

	@Test
	void completePayment_chargedButOrderCancelledMeanwhile_isRefunded() {
		Payment payment = payment(PaymentStatus.PROCESSING, LocalDateTime.now());
		payment.setOrderCancelled(true);
		when(paymentRepository.findById(payment.getId())).thenReturn(Optional.of(payment));

		Payment result = paymentService.completePayment(payment.getId(), true);

		assertThat(result.getStatus()).isEqualTo(PaymentStatus.REFUNDED);
		assertThat(publishedEvent().status()).isEqualTo("REFUNDED");
	}

	@Test
	void completePayment_alreadyResolved_isLeftAlone() {
		Payment payment = payment(PaymentStatus.SUCCESS, LocalDateTime.now());
		when(paymentRepository.findById(payment.getId())).thenReturn(Optional.of(payment));

		Payment result = paymentService.completePayment(payment.getId(), false);

		assertThat(result.getStatus()).isEqualTo(PaymentStatus.SUCCESS);
		verify(paymentRepository, never()).save(any());
		verifyNoInteractions(eventPublisher);
	}

	@Test
	void handleCancellation_ofAnAlreadyPaidOrder_refundsThePayment() {
		Payment payment = payment(PaymentStatus.SUCCESS, LocalDateTime.now());
		when(paymentRepository.findByOrderId(ORDER_ID)).thenReturn(Optional.of(payment));
		when(paymentRepository.findById(payment.getId())).thenReturn(Optional.of(payment));

		paymentService.handleCancellation(new OrderEvent(ORDER_ID, USER_ID, payment.getAmount(), "CANCELLED"));

		assertThat(payment.getStatus()).isEqualTo(PaymentStatus.REFUNDED);
		verify(paymentRepository).save(payment);
		assertThat(publishedEvent().status()).isEqualTo("REFUNDED");
	}

	@Test
	void getStatusesForOrders_givesOneRowPerExistingPayment() {
		when(paymentRepository.findByOrderIdIn(List.of(ORDER_ID, 999L)))
				.thenReturn(List.of(payment(PaymentStatus.SUCCESS, LocalDateTime.now())));

		List<PaymentStatusResponse> statuses = paymentService.getStatusesForOrders(List.of(ORDER_ID, 999L));

		assertThat(statuses).containsExactly(new PaymentStatusResponse(ORDER_ID, "SUCCESS"));
	}

	@Test
	void getStatusesForOrders_moreThan50Ids_isRefused() {
		List<Long> ids = LongStream.rangeClosed(1, 51).boxed().toList();

		assertThatThrownBy(() -> paymentService.getStatusesForOrders(ids)).isInstanceOf(BadRequestException.class);
		verifyNoInteractions(paymentRepository);
	}

	private static Payment payment(PaymentStatus status, LocalDateTime createdAt) {
		Payment payment = Payment.builder().id(5L).orderId(ORDER_ID).userId(USER_ID)
				.amount(new BigDecimal("999.00")).status(status).build();
		payment.setCreatedAt(createdAt);
		return payment;
	}

	private PaymentEvent publishedEvent() {
		ArgumentCaptor<PaymentEvent> captor = ArgumentCaptor.forClass(PaymentEvent.class);
		verify(eventPublisher).publishEvent(captor.capture());
		return captor.getValue();
	}
}
