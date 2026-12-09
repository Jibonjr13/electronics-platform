-- =========================================================
-- V16: Product Review Comments, Nested Replies and Likes
-- =========================================================

CREATE TABLE product_review_comments (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    review_id BIGINT UNSIGNED NOT NULL,
    user_id BIGINT UNSIGNED NOT NULL,
    parent_comment_id BIGINT UNSIGNED NULL,
    content VARCHAR(2000) NOT NULL,
    edited_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),

    INDEX idx_review_comments_timeline (
        review_id, parent_comment_id, created_at, id
    ),
    INDEX idx_review_comments_user (user_id, created_at),
    INDEX idx_review_comments_parent (parent_comment_id),

    CONSTRAINT fk_review_comments_review
        FOREIGN KEY (review_id)
        REFERENCES product_reviews(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_review_comments_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_review_comments_parent
        FOREIGN KEY (parent_comment_id)
        REFERENCES product_review_comments(id)
        ON DELETE CASCADE,

    CONSTRAINT chk_review_comments_content
        CHECK (CHAR_LENGTH(TRIM(content)) > 0)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
COLLATE=utf8mb4_0900_ai_ci;


CREATE TABLE product_review_likes (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    review_id BIGINT UNSIGNED NOT NULL,
    user_id BIGINT UNSIGNED NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    UNIQUE KEY uk_review_likes_review_user (review_id, user_id),
    INDEX idx_review_likes_user (user_id, created_at),

    CONSTRAINT fk_review_likes_review
        FOREIGN KEY (review_id)
        REFERENCES product_reviews(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_review_likes_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE RESTRICT

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
COLLATE=utf8mb4_0900_ai_ci;


CREATE TABLE product_review_comment_likes (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    comment_id BIGINT UNSIGNED NOT NULL,
    user_id BIGINT UNSIGNED NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    UNIQUE KEY uk_comment_likes_comment_user (comment_id, user_id),
    INDEX idx_comment_likes_user (user_id, created_at),

    CONSTRAINT fk_comment_likes_comment
        FOREIGN KEY (comment_id)
        REFERENCES product_review_comments(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_comment_likes_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE RESTRICT

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
COLLATE=utf8mb4_0900_ai_ci;

-- End of V16
