# 个性化旅游行程规划助手：MySQL 表结构

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS app_user (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(64) NOT NULL UNIQUE,
    password_hash VARCHAR(160) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS poi_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    city VARCHAR(32) NOT NULL,
    name VARCHAR(128) NOT NULL,
    category VARCHAR(16) NOT NULL,
    district VARCHAR(64) NOT NULL,
    lng DECIMAL(10, 6) NOT NULL,
    lat DECIMAL(9, 6) NOT NULL,
    price DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    duration_min INT NOT NULL DEFAULT 120,
    indoor BOOLEAN NOT NULL DEFAULT FALSE,
    closed_weekday INT NULL,
    stock INT NOT NULL DEFAULT 100,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_poi_city_category (city, category)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS itinerary_plan (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(128) NOT NULL,
    city VARCHAR(32) NOT NULL,
    start_date DATE NOT NULL,
    days INT NOT NULL,
    traveler_count INT NOT NULL,
    budget DECIMAL(12, 2) NOT NULL,
    total_cost DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    preference VARCHAR(500),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_plan_user (user_id),
    CONSTRAINT fk_plan_user FOREIGN KEY (user_id) REFERENCES app_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS itinerary_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    plan_id BIGINT NOT NULL,
    day_index INT NOT NULL,
    sort_order INT NOT NULL,
    poi_id BIGINT NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    transit_min INT NOT NULL DEFAULT 0,
    transit_km DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    transit_cost DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    item_cost DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    note VARCHAR(500),
    INDEX idx_item_plan_day (plan_id, day_index, sort_order),
    CONSTRAINT fk_item_plan FOREIGN KEY (plan_id) REFERENCES itinerary_plan (id) ON DELETE CASCADE,
    CONSTRAINT fk_item_poi FOREIGN KEY (poi_id) REFERENCES poi_item (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS booking_order (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_no VARCHAR(64) NOT NULL UNIQUE,
    user_id BIGINT NOT NULL,
    poi_id BIGINT NOT NULL,
    qty INT NOT NULL,
    visit_date DATE NOT NULL,
    unit_price DECIMAL(10, 2) NOT NULL,
    total_amount DECIMAL(12, 2) NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_order_user (user_id),
    CONSTRAINT fk_order_user FOREIGN KEY (user_id) REFERENCES app_user (id),
    CONSTRAINT fk_order_poi FOREIGN KEY (poi_id) REFERENCES poi_item (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
