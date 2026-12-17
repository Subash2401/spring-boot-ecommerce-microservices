-- V1: the complete order_db schema (MySQL). Flyway runs it once on an empty database.
-- Hibernate only checks the tables against the entities (ddl-auto=validate), it never changes them.
-- Never edit this file after it has been applied: put a change in V2__short_description.sql.

CREATE TABLE orders (
  id bigint NOT NULL AUTO_INCREMENT,
  user_id bigint DEFAULT NULL,
  status varchar(30) DEFAULT NULL,               -- PENDING, AWAITING_PAYMENT, CONFIRMED, CANCELLED
  cancellation_reason varchar(30) DEFAULT NULL,  -- only for CANCELLED orders
  total_amount decimal(10,2) NOT NULL,
  created_at datetime(6) DEFAULT NULL,
  version bigint NOT NULL,                       -- optimistic lock (@Version)
  PRIMARY KEY (id),
  KEY idx_orders_user_created (user_id, created_at)   -- "my orders", newest first
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- The lines of an order; price and product name are copied at order time
CREATE TABLE order_items (
  id bigint NOT NULL AUTO_INCREMENT,
  order_id bigint NOT NULL,
  product_id varchar(255) DEFAULT NULL,
  product_name varchar(255) DEFAULT NULL,
  quantity int NOT NULL,
  price decimal(10,2) NOT NULL,
  PRIMARY KEY (id),
  KEY idx_order_items_order (order_id),
  CONSTRAINT fk_order_items_order FOREIGN KEY (order_id) REFERENCES orders (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Outbox: events written in the same transaction as the change, sent to Kafka by OutboxPublisher
CREATE TABLE outbox_events (
  id bigint NOT NULL AUTO_INCREMENT,
  topic varchar(100) NOT NULL,
  event_key varchar(100) NOT NULL,
  payload text NOT NULL,
  status varchar(20) NOT NULL,
  created_at datetime(6) NOT NULL,
  sent_at datetime(6) DEFAULT NULL,
  PRIMARY KEY (id),
  KEY idx_outbox_status_id (status, id),         -- OutboxPublisher reads the oldest PENDING rows first
  CONSTRAINT chk_outbox_status CHECK (status IN ('PENDING', 'SENT'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ShedLock: makes each @Scheduled job run on one instance at a time
CREATE TABLE shedlock (
  name varchar(64) NOT NULL,
  lock_until timestamp(3) NOT NULL,
  locked_at timestamp(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  locked_by varchar(255) NOT NULL,
  PRIMARY KEY (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
