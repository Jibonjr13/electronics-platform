CREATE TABLE homepage_banners (
  id BIGINT NOT NULL AUTO_INCREMENT,
  title VARCHAR(160) NOT NULL,
  desktop_image_url VARCHAR(700) NOT NULL,
  mobile_image_url VARCHAR(700) NULL,
  target_url VARCHAR(700) NULL,
  display_order INT NOT NULL DEFAULT 0,
  enabled BOOLEAN NOT NULL DEFAULT TRUE,
  starts_at DATETIME(6) NULL,
  ends_at DATETIME(6) NULL,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  KEY idx_home_banner_live (enabled, starts_at, ends_at, display_order),
  CONSTRAINT chk_home_banner_dates CHECK (ends_at IS NULL OR starts_at IS NULL OR ends_at > starts_at)
) ENGINE=InnoDB;

CREATE TABLE homepage_announcements (
  id BIGINT NOT NULL AUTO_INCREMENT,
  message VARCHAR(300) NOT NULL,
  target_url VARCHAR(700) NULL,
  enabled BOOLEAN NOT NULL DEFAULT TRUE,
  starts_at DATETIME(6) NULL,
  ends_at DATETIME(6) NULL,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  KEY idx_home_announcement_live (enabled, starts_at, ends_at),
  CONSTRAINT chk_home_announcement_dates CHECK (ends_at IS NULL OR starts_at IS NULL OR ends_at > starts_at)
) ENGINE=InnoDB;

CREATE TABLE homepage_app_settings (
  id BIGINT NOT NULL,
  enabled BOOLEAN NOT NULL DEFAULT FALSE,
  qr_image_url VARCHAR(700) NULL,
  play_store_url VARCHAR(700) NULL,
  app_store_url VARCHAR(700) NULL,
  web_app_url VARCHAR(700) NULL,
  updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  CONSTRAINT chk_home_app_singleton CHECK (id = 1)
) ENGINE=InnoDB;
INSERT INTO homepage_app_settings (id, enabled) VALUES (1, FALSE);

CREATE TABLE flash_sale_campaigns (
  id BIGINT NOT NULL AUTO_INCREMENT,
  name VARCHAR(160) NOT NULL,
  description TEXT NULL,
  starts_at DATETIME(6) NOT NULL,
  ends_at DATETIME(6) NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
  display_order INT NOT NULL DEFAULT 0,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  KEY idx_flash_sale_live (status, starts_at, ends_at),
  CONSTRAINT chk_flash_sale_dates CHECK (ends_at > starts_at),
  CONSTRAINT chk_flash_sale_status CHECK (status IN ('DRAFT','ACTIVE','PAUSED','ENDED'))
) ENGINE=InnoDB;

CREATE TABLE flash_sale_items (
  id BIGINT NOT NULL AUTO_INCREMENT,
  campaign_id BIGINT NOT NULL,
  product_id BIGINT UNSIGNED NOT NULL,
  sale_price DECIMAL(12,2) NOT NULL,
  quantity_limit INT NOT NULL,
  reserved_quantity INT NOT NULL DEFAULT 0,
  sold_quantity INT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_flash_sale_product (campaign_id, product_id),
  KEY idx_flash_sale_item_product (product_id),
  CONSTRAINT fk_flash_sale_item_campaign FOREIGN KEY (campaign_id) REFERENCES flash_sale_campaigns(id) ON DELETE CASCADE,
  CONSTRAINT fk_flash_sale_item_product FOREIGN KEY (product_id) REFERENCES products(id),
  CONSTRAINT chk_flash_sale_price CHECK (sale_price >= 0),
  CONSTRAINT chk_flash_sale_quantity CHECK (quantity_limit > 0 AND reserved_quantity >= 0 AND sold_quantity >= 0 AND reserved_quantity + sold_quantity <= quantity_limit)
) ENGINE=InnoDB;

CREATE TABLE chatbot_support_tickets (
  id BIGINT NOT NULL AUTO_INCREMENT,
  customer_id BIGINT UNSIGNED NOT NULL,
  subject VARCHAR(160) NOT NULL,
  message TEXT NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  KEY idx_chat_ticket_status_created (status, created_at),
  KEY idx_chat_ticket_customer_created (customer_id, created_at),
  CONSTRAINT fk_chat_ticket_customer FOREIGN KEY (customer_id) REFERENCES users(id),
  CONSTRAINT chk_chat_ticket_status CHECK (status IN ('OPEN','IN_PROGRESS','RESOLVED','CLOSED'))
) ENGINE=InnoDB;
ALTER TABLE order_items ADD COLUMN flash_sale_item_id BIGINT NULL;
ALTER TABLE order_items ADD CONSTRAINT fk_order_item_flash_sale FOREIGN KEY (flash_sale_item_id) REFERENCES flash_sale_items(id);
