package com.subash.paymentservice.scheduler;

import java.time.LocalDateTime;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.subash.paymentservice.model.PaymentStatus;
import com.subash.paymentservice.repository.PaymentRepository;
import com.subash.paymentservice.service.PaymentService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

// The @Version claim makes sure an expired payment can never be charged
@Component
@RequiredArgsConstructor
@Slf4j
public class PaymentExpiryJob {

	private final PaymentRepository paymentRepository;
	private final PaymentService paymentService;

	@Value("${payment.window-minutes:15}")
	private long paymentWindowMinutes;

	@Scheduled(fixedDelay = 60000)
	@SchedulerLock(name = "paymentExpiryJob", lockAtMostFor = "PT50S")
	public void expireUnpaidPayments() {
		LocalDateTime cutoff = LocalDateTime.now().minusMinutes(paymentWindowMinutes);
		paymentRepository.findByStatusAndCreatedAtBefore(PaymentStatus.PENDING, cutoff).forEach(payment -> {
			try {
				paymentService.expirePayment(payment.getId());
			} catch (Exception e) {
				log.error("Could not expire payment {}, will retry next run", payment.getId(), e);
			}
		});
	}
}
