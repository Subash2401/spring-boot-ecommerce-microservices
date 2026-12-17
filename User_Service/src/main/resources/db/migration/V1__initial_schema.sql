-- V1: the complete userdb schema (MySQL). Flyway runs it once on an empty database.
-- Hibernate only checks the tables against the entities (ddl-auto=validate), it never changes them.
-- Never edit this file after it has been applied: put a change in V2__short_description.sql.

CREATE TABLE users (
  id bigint NOT NULL AUTO_INCREMENT,
  name varchar(100) NOT NULL,
  username varchar(20) NOT NULL,                 -- lower case, 3-20 of a-z 0-9 . _ -
  password varchar(60) NOT NULL,                 -- BCrypt hash (always 60 characters)
  recovery_code_hash varchar(60) DEFAULT NULL,   -- BCrypt hash of the recovery code; NULL = none (the seeded admin)
  failed_login_attempts int NOT NULL DEFAULT 0,  -- wrong passwords in a row
  locked_until datetime(6) DEFAULT NULL,         -- login refused until then
  failed_recovery_attempts int NOT NULL DEFAULT 0,  -- wrong recovery codes in a row
  recovery_locked_until datetime(6) DEFAULT NULL,   -- password reset refused until then
  PRIMARY KEY (id),
  UNIQUE KEY uk_users_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- One row per role of a user (ADMIN, USER)
CREATE TABLE user_roles (
  user_id bigint NOT NULL,
  role varchar(30) NOT NULL,
  PRIMARY KEY (user_id, role),
  CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Refresh tokens: only the SHA-256 hash is stored; family_id groups one login session
CREATE TABLE refresh_tokens (
  id bigint NOT NULL AUTO_INCREMENT,
  user_id bigint NOT NULL,
  token_hash varchar(64) NOT NULL,
  family_id varchar(36) NOT NULL,
  created_at datetime(6) NOT NULL,
  expires_at datetime(6) NOT NULL,
  family_expires_at datetime(6) NOT NULL,
  revoked bit(1) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_refresh_tokens_hash (token_hash),
  KEY idx_refresh_family (family_id),
  KEY idx_refresh_family_expires (family_expires_at),   -- RefreshTokenCleanupJob
  KEY idx_refresh_user (user_id)                        -- end all sessions of a user (password reset)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ShedLock: makes each @Scheduled job run on one instance at a time
CREATE TABLE shedlock (
  name varchar(64) NOT NULL,
  lock_until timestamp(3) NOT NULL,
  locked_at timestamp(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  locked_by varchar(255) NOT NULL,
  PRIMARY KEY (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
