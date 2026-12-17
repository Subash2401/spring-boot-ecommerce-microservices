package com.subash.productservice.service;

import java.time.LocalDateTime;
import java.util.List;

import org.bson.Document;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import com.subash.productservice.kafka.OrderEventItem;
import com.subash.productservice.model.Product;
import com.subash.productservice.model.Reservation;
import com.subash.productservice.model.StockHold;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

// Each step is one conditional atomic update per document, so retries never move stock twice
@Service
@RequiredArgsConstructor
@Slf4j
public class InventoryService {

	private final MongoTemplate mongoTemplate;

	public Reservation startOrResume(Long orderId, List<OrderEventItem> items) {
		Reservation existing = findReservation(orderId);
		if (existing != null) {
			return existing;
		}
		try {
			return mongoTemplate.insert(new Reservation(null, orderId, items, "RESERVING"));
		} catch (DuplicateKeyException e) {
			return findReservation(orderId);
		}
	}

	// If one item is short, holds already taken are given back
	public boolean reserve(Long orderId, List<OrderEventItem> items) {
		for (OrderEventItem item : items) {
			if (!holdStock(orderId, item)) {
				log.warn("Not enough stock for product {} (order {})", item.getProductId(), orderId);
				releaseHolds(orderId);
				return false;
			}
		}
		return true;
	}

	private boolean holdStock(Long orderId, OrderEventItem item) {
		Query enoughStockAndNoHoldYet = Query.query(Criteria.where("id").is(item.getProductId())
				.and("quantity").gte(item.getQuantity()).and("holds.orderId").ne(orderId));
		Update takeStock = new Update().inc("quantity", -item.getQuantity())
				.push("holds", new StockHold(orderId, item.getQuantity(), false, LocalDateTime.now()))
				.inc("version", 1);
		if (mongoTemplate.updateFirst(enoughStockAndNoHoldYet, takeStock, Product.class).getModifiedCount() == 1) {
			return true;
		}
		// Not changed: a retry, or not enough stock
		return mongoTemplate.exists(
				Query.query(Criteria.where("id").is(item.getProductId()).and("holds.orderId").is(orderId)),
				Product.class);
	}

	public void markReservation(Long orderId, String status) {
		mongoTemplate.updateFirst(Query.query(Criteria.where("orderId").is(orderId)),
				new Update().set("status", status), Reservation.class);
	}

	public void confirmForOrder(Long orderId) {
		mongoTemplate.updateMulti(Query.query(Criteria.where("holds.orderId").is(orderId)),
				new Update().set("holds.$[hold].paid", true).filterArray(Criteria.where("hold.orderId").is(orderId)),
				Product.class);
		mongoTemplate.updateFirst(Query.query(Criteria.where("orderId").is(orderId).and("status").is("RESERVED")),
				new Update().set("status", "CONFIRMED"), Reservation.class);
	}

	public void releaseForOrder(Long orderId) {
		int released = releaseHolds(orderId);
		markReservation(orderId, "RELEASED");
		if (released > 0) {
			log.info("Released held stock for order {} ({} products)", orderId, released);
		} else {
			log.info("No held stock for order {}, nothing to release", orderId);
		}
	}

	// The "hold still there" condition makes a second call a no-op
	private int releaseHolds(Long orderId) {
		int released = 0;
		List<Product> products = mongoTemplate.find(Query.query(Criteria.where("holds.orderId").is(orderId)),
				Product.class);
		for (Product product : products) {
			for (StockHold hold : product.getHolds()) {
				if (!orderId.equals(hold.getOrderId())) {
					continue;
				}
				Query stillHeld = Query.query(Criteria.where("id").is(product.getId()).and("holds.orderId").is(orderId));
				Update giveBack = new Update().inc("quantity", hold.getQuantity())
						.pull("holds", new Document("orderId", orderId)).inc("version", 1);
				released += (int) mongoTemplate.updateFirst(stillHeld, giveBack, Product.class).getModifiedCount();
			}
		}
		return released;
	}

	private Reservation findReservation(Long orderId) {
		return mongoTemplate.findOne(Query.query(Criteria.where("orderId").is(orderId)), Reservation.class);
	}
}
