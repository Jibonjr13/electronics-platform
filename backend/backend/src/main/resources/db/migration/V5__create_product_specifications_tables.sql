
-- 1. Specification Attributes
CREATE TABLE specification_attributes (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    name VARCHAR(100) NOT NULL,
    code VARCHAR(120) NOT NULL,
    data_type VARCHAR(20) NOT NULL,
    unit VARCHAR(30),
    is_filterable BOOLEAN NOT NULL DEFAULT FALSE,
    is_comparable BOOLEAN NOT NULL DEFAULT TRUE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),
    CONSTRAINT uk_specification_attributes_code UNIQUE (code),

    CONSTRAINT chk_specification_data_type
        CHECK (data_type IN ('TEXT', 'NUMBER', 'BOOLEAN', 'OPTION')),

    INDEX idx_specification_attributes_active (is_active)
);

-- 2. Specification Options
CREATE TABLE specification_options (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    attribute_id BIGINT UNSIGNED NOT NULL,
    value VARCHAR(150) NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,

    PRIMARY KEY (id),

    CONSTRAINT uk_specification_option_value
        UNIQUE (attribute_id, value),

    CONSTRAINT uk_specification_option_attribute
        UNIQUE (id, attribute_id),

    CONSTRAINT fk_specification_options_attribute
        FOREIGN KEY (attribute_id)
        REFERENCES specification_attributes(id)
        ON DELETE RESTRICT,

    CONSTRAINT chk_specification_option_sort
        CHECK (sort_order >= 0),

    INDEX idx_specification_options_attribute (attribute_id)
);

-- 3. Category-wise Specification Configuration
CREATE TABLE category_specifications (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    category_id BIGINT UNSIGNED NOT NULL,
    attribute_id BIGINT UNSIGNED NOT NULL,
    is_required BOOLEAN NOT NULL DEFAULT FALSE,
    sort_order INT NOT NULL DEFAULT 0,

    PRIMARY KEY (id),

    CONSTRAINT uk_category_specification
        UNIQUE (category_id, attribute_id),

    CONSTRAINT fk_category_specifications_category
        FOREIGN KEY (category_id)
        REFERENCES categories(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_category_specifications_attribute
        FOREIGN KEY (attribute_id)
        REFERENCES specification_attributes(id)
        ON DELETE RESTRICT,

    CONSTRAINT chk_category_specification_sort
        CHECK (sort_order >= 0),

    INDEX idx_category_specifications_attribute (attribute_id)
);

-- 4. Product Specification Values
CREATE TABLE product_specifications (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    product_id BIGINT UNSIGNED NOT NULL,
    attribute_id BIGINT UNSIGNED NOT NULL,
    text_value VARCHAR(1000),
    number_value DECIMAL(18, 4),
    boolean_value BOOLEAN,
    option_id BIGINT UNSIGNED,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),

    CONSTRAINT uk_product_specification
        UNIQUE (product_id, attribute_id),

    CONSTRAINT fk_product_specifications_product
        FOREIGN KEY (product_id)
        REFERENCES products(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_product_specifications_attribute
        FOREIGN KEY (attribute_id)
        REFERENCES specification_attributes(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_product_specifications_option
        FOREIGN KEY (option_id, attribute_id)
        REFERENCES specification_options(id, attribute_id)
        ON DELETE RESTRICT,

    CONSTRAINT chk_product_specification_single_value
        CHECK (
            (text_value IS NOT NULL) +
            (number_value IS NOT NULL) +
            (boolean_value IS NOT NULL) +
            (option_id IS NOT NULL) = 1
        ),

    INDEX idx_product_specifications_attribute (attribute_id),
    INDEX idx_product_specifications_number (attribute_id, number_value),
    INDEX idx_product_specifications_option (attribute_id, option_id)
);
