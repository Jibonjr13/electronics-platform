CREATE TABLE marketplace_categories (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    name VARCHAR(80) NOT NULL,
    slug VARCHAR(100) NOT NULL,
    icon VARCHAR(40) NULL,
    sort_order INT NOT NULL DEFAULT 0,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id),
    UNIQUE KEY uk_marketplace_categories_slug (slug),
    UNIQUE KEY uk_marketplace_categories_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

INSERT INTO marketplace_categories (name, slug, icon, sort_order) VALUES
('Electronics', 'electronics', 'laptop', 1),
('Mobile Phones', 'mobile-phones', 'smartphone', 2),
('Computers', 'computers', 'monitor', 3),
('Home & Living', 'home-living', 'house', 4),
('Fashion', 'fashion', 'shirt', 5),
('Vehicles', 'vehicles', 'car', 6),
('Property', 'property', 'building', 7),
('Sports & Outdoors', 'sports-outdoors', 'bike', 8),
('Books & Education', 'books-education', 'book-open', 9),
('Other', 'other', 'package', 10);

CREATE TABLE marketplace_listings (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    seller_user_id BIGINT UNSIGNED NOT NULL,
    category_id BIGINT UNSIGNED NOT NULL,
    title VARCHAR(160) NOT NULL,
    description TEXT NOT NULL,
    price DECIMAL(12,2) NOT NULL,
    condition_type VARCHAR(12) NOT NULL,
    image_url VARCHAR(1000) NULL,
    city VARCHAR(100) NOT NULL,
    district VARCHAR(100) NOT NULL,
    division VARCHAR(100) NULL,
    country VARCHAR(100) NOT NULL DEFAULT 'Bangladesh',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    view_count BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY idx_marketplace_feed (status, created_at, id),
    KEY idx_marketplace_seller (seller_user_id, status, created_at),
    KEY idx_marketplace_category (category_id, status, created_at),
    KEY idx_marketplace_price (status, price),
    CONSTRAINT fk_marketplace_listing_seller FOREIGN KEY (seller_user_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT fk_marketplace_listing_category FOREIGN KEY (category_id) REFERENCES marketplace_categories(id) ON DELETE RESTRICT,
    CONSTRAINT chk_marketplace_listing_price CHECK (price >= 0),
    CONSTRAINT chk_marketplace_listing_condition CHECK (condition_type IN ('NEW', 'USED')),
    CONSTRAINT chk_marketplace_listing_status CHECK (status IN ('DRAFT', 'ACTIVE', 'SOLD', 'HIDDEN', 'REMOVED', 'EXPIRED', 'DELETED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE marketplace_saved_listings (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id BIGINT UNSIGNED NOT NULL,
    listing_id BIGINT UNSIGNED NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_marketplace_saved_user_listing (user_id, listing_id),
    KEY idx_marketplace_saved_user_created (user_id, created_at),
    CONSTRAINT fk_marketplace_saved_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT fk_marketplace_saved_listing FOREIGN KEY (listing_id) REFERENCES marketplace_listings(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
