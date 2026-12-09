-- One conversation per pair of users (like a normal messenger thread), regardless of how many listings they discuss.
-- 1) Pick the oldest conversation of each user pair as the one to keep.
CREATE TABLE tmp_conv_map AS
SELECT c.id AS old_id,
       (SELECT MIN(c2.id) FROM marketplace_conversations c2
         WHERE LEAST(c2.buyer_user_id, c2.seller_user_id) = LEAST(c.buyer_user_id, c.seller_user_id)
           AND GREATEST(c2.buyer_user_id, c2.seller_user_id) = GREATEST(c.buyer_user_id, c.seller_user_id)) AS keep_id
FROM marketplace_conversations c;

-- 2) Remember the most recently active listing and activity time of each merged thread.
CREATE TABLE tmp_conv_keep AS
SELECT k.keep_id,
       (SELECT c.listing_id FROM marketplace_conversations c JOIN tmp_conv_map m ON m.old_id = c.id
         WHERE m.keep_id = k.keep_id ORDER BY COALESCE(c.last_message_at, c.created_at) DESC, c.id DESC LIMIT 1) AS listing_id,
       (SELECT MAX(COALESCE(c.last_message_at, c.created_at)) FROM marketplace_conversations c JOIN tmp_conv_map m ON m.old_id = c.id
         WHERE m.keep_id = k.keep_id) AS last_at,
       (SELECT COUNT(*) FROM tmp_conv_map m WHERE m.keep_id = k.keep_id) AS members
FROM (SELECT DISTINCT keep_id FROM tmp_conv_map) k;

-- 3) Move every message into the kept conversation, then drop the duplicates (typing rows cascade).
UPDATE marketplace_messages msg
JOIN tmp_conv_map m ON m.old_id = msg.conversation_id
SET msg.conversation_id = m.keep_id
WHERE m.old_id <> m.keep_id;

DELETE c FROM marketplace_conversations c
JOIN tmp_conv_map m ON m.old_id = c.id
WHERE m.old_id <> m.keep_id;

UPDATE marketplace_conversations c
JOIN tmp_conv_keep k ON k.keep_id = c.id
SET c.listing_id = k.listing_id,
    c.last_message_at = k.last_at,
    c.buyer_deleted_at = IF(k.members > 1, NULL, c.buyer_deleted_at),
    c.seller_deleted_at = IF(k.members > 1, NULL, c.seller_deleted_at);

DROP TABLE tmp_conv_map;
DROP TABLE tmp_conv_keep;

-- 4) Enforce it from now on (order-independent: A→B and B→A are the same pair).
ALTER TABLE marketplace_conversations
  ADD COLUMN pair_low BIGINT UNSIGNED GENERATED ALWAYS AS (LEAST(buyer_user_id, seller_user_id)) STORED,
  ADD COLUMN pair_high BIGINT UNSIGNED GENERATED ALWAYS AS (GREATEST(buyer_user_id, seller_user_id)) STORED,
  ADD UNIQUE KEY uk_marketplace_conversation_pair (pair_low, pair_high);
