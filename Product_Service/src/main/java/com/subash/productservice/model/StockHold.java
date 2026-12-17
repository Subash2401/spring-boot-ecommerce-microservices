package com.subash.productservice.model;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Inside the product document, so stock and hold change in one atomic update
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class StockHold {

	private Long orderId;
	private long quantity;
	// Kept for a while so a refund can still give the stock back
	private boolean paid;
	private LocalDateTime createdAt;
}
