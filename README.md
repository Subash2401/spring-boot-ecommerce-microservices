# E-Cart: e-commerce microservices with Spring Boot

[![CI](https://github.com/Subash2401/spring-boot-ecommerce-microservices/actions/workflows/ci.yml/badge.svg)](https://github.com/Subash2401/spring-boot-ecommerce-microservices/actions/workflows/ci.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

A small online shop built as eight Spring Boot services with a plain-JavaScript frontend.
Orders run as a Kafka saga with an outbox, idempotent consumers and stock holds that cannot
oversell.

**Live demo:** http://3.106.163.38 (plain HTTP, test data; don't reuse a real password)

## Features

- Sign up with a username (no email), log in, reset a forgotten password with a one-time
  recovery code.
- Browse products, cart, place an order, pay within 15 minutes (mock gateway, declines 20%),
  cancel, in-app notifications.
- Admin pages: products (CRUD), orders (view only), users (delete). Admins do not shop.

## Architecture

```
Browser ─ nginx (prod) ─ API Gateway :8080 (JWT, rate limit, routing; Redis)
                           │
   User :8082     Product :8081   Order :8083   Payment :8084   Notification :8085
   MySQL          MongoDB         MySQL         PostgreSQL      MongoDB
                  └────────── Kafka: order / inventory / payment events ──────────┘

   Config Server :8888 (settings from Git)   Eureka :8761 (discovery)
```

Order saga: Order `PENDING` → Product holds stock → Payment opens a payment → user pays →
Order `CONFIRMED`. Every failure (out of stock, declined, expired, cancelled) releases the stock.

## Stack

Java 21, Spring Boot 4.1, Spring Cloud 2025.1 (Gateway, Config, Eureka, OpenFeign), Spring
Security + JWT, Kafka 4.3 (KRaft), MySQL 8.4, PostgreSQL 17, MongoDB 8, Redis 7, Flyway,
Resilience4j, ShedLock, springdoc-openapi, JUnit 6, Mockito, Testcontainers, Docker Compose,
GitHub Actions, nginx, vanilla JS + Bootstrap 5.

## Run locally

Needs Docker Desktop (4 GB is enough), JDK 21 and VS Code with Live Server.

```bash
git clone https://github.com/Subash2401/spring-boot-ecommerce-microservices.git
cd spring-boot-ecommerce-microservices
cp .env.example .env      # fill in every value
docker compose up -d --build
docker compose ps         # wait until all are healthy
```

To use the example settings in this repo, set in `.env`:
`CONFIG_GIT_URI=https://github.com/Subash2401/spring-boot-ecommerce-microservices.git` and
`CONFIG_GIT_SEARCH_PATHS=config-repo-example`.

Open `frontend/` in VS Code, click **Go Live** and use **http://localhost:5501** (the only
origin the gateway allows). Swagger UI: http://localhost:8080/swagger-ui.html.

Tests (Docker must run for the database tests): `cd Order_Service && ./mvnw verify`

## Deploy

One server (Ubuntu 24.04, x86 or ARM): 4 GB RAM + 4 GB swap minimum, 8 GB recommended.
Open only ports 22 and 80. Then:

```bash
curl -fsSL https://get.docker.com | sudo sh && sudo usermod -aG docker ubuntu   # log in again
git clone https://github.com/Subash2401/spring-boot-ecommerce-microservices.git ecommerce
cd ecommerce && cp .env.example .env && chmod 600 .env   # new random passwords and JWT_SECRET
docker compose -f compose.prod.yaml up -d --build
```

Only nginx is public (port 80, plain HTTP). Update: `git pull && docker compose -f
compose.prod.yaml up -d --build`. Start with empty databases: `down`, then
`docker volume rm` the `ecommerce-prod_*-data` volumes, then `up -d --build`.

Dead-letter messages: `docker compose logs | grep "Sending message to"` shows the topic,
partition and offset; nothing reads the `*-dlt` topics automatically.

## Trade-offs

- Mock payment gateway; one server and one Kafka broker; no monitoring.
- Plain HTTP in production (demo with test data).
- Kafka topics are not ordered against each other, so a cancel racing a payment can briefly
  show both messages; the final state is consistent.
- Deleted users are blocked at the gateway through Redis; if Redis is down, requests are let
  through and deleting a user is refused.
