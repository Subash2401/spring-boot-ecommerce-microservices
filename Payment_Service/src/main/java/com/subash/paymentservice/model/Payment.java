package com.subash.paymentservice.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "payments")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class Payment {

	@Id
	@GeneratedValue(strategy=GenerationType.IDENTITY)
	private Long id;
	
	@Column(unique = true)
	private Long orderId;
	private Long userId;
	@Column(precision = 10, scale = 2)
	private BigDecimal amount;
	
	@Enumerated(EnumType.STRING)
	// VARCHAR, so Hibernate adds no CHECK constraint that blocks new statuses
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(length = 20)
	private PaymentStatus status;
	
	private String transactionId;
	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;

	// Optimistic lock: of two concurrent changes only one wins
	@Version
	@Column(nullable = false)
	private Long version;

	// Cancelled while PROCESSING: a later successful charge is refunded
	@Builder.Default
	@Column(nullable = false)
	private boolean orderCancelled = false;
	
	@PrePersist
	protected void onCreate() {
		createdAt = LocalDateTime.now();
		updatedAt = LocalDateTime.now();
	}
	
	@PreUpdate
	protected void onUpdate() {
		updatedAt = LocalDateTime.now();
	}

}
