package com.electronics.backend.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Private storage for images sent inside Marketplace chats.
 * Files live outside the publicly mapped /uploads folders and can only be read through
 * GET /api/marketplace/chat-images/{file} by members of the conversation they belong to.
 */
@Service
public class MarketplaceChatImageService {

    public static final String URL_PREFIX = "/api/marketplace/chat-images/";
    public static final Pattern FILENAME = Pattern.compile("^[a-f0-9-]{36}\\.(jpg|png|webp|avif)$");

    private final JdbcTemplate jdbc;

    @Value("${MARKETPLACE_CHAT_UPLOAD_DIR:uploads/marketplace-chat}")
    private String uploadDirectory;

    public MarketplaceChatImageService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public record StoredImage(Resource resource, String contentType) {}

    private long userId(String email) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id,marketplace_restricted FROM users WHERE email=? AND account_status='ACTIVE'", email);
        if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        if (Boolean.TRUE.equals(rows.get(0).get("marketplace_restricted")))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Marketplace access is restricted.");
        return ((Number) rows.get(0).get("id")).longValue();
    }

    private boolean isMember(long userId, long conversationId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM marketplace_conversations WHERE id=? AND (buyer_user_id=? OR seller_user_id=?)",
                Integer.class, conversationId, userId, userId);
        return count != null && count > 0;
    }

    private Path root() throws IOException {
        Path root = Paths.get(uploadDirectory).toAbsolutePath().normalize();
        Files.createDirectories(root);
        return root;
    }

    public Map<String, String> store(String email, long conversationId, MultipartFile file) {
        long uid = userId(email);
        if (!isMember(uid, conversationId)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        Integer blocked = jdbc.queryForObject(
                "SELECT COUNT(*) FROM marketplace_conversations c JOIN marketplace_user_blocks b ON " +
                "((b.blocker_user_id=c.buyer_user_id AND b.blocked_user_id=c.seller_user_id) OR (b.blocker_user_id=c.seller_user_id AND b.blocked_user_id=c.buyer_user_id)) WHERE c.id=?",
                Integer.class, conversationId);
        if (blocked != null && blocked > 0) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Messaging is unavailable");
        if (file == null || file.isEmpty() || file.getSize() > 5 * 1024 * 1024)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose an image up to 5 MB.");

        String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        String extension = switch (contentType) {
            case "image/jpeg" -> ".jpg";
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            case "image/avif" -> ".avif";
            default -> throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Only JPG, PNG, WEBP and AVIF images are allowed.");
        };
        try {
            byte[] header;
            try (var probe = file.getInputStream()) { header = probe.readNBytes(16); }
            boolean valid = switch (contentType) {
                case "image/jpeg" -> header.length >= 3 && (header[0] & 0xff) == 0xff && (header[1] & 0xff) == 0xd8 && (header[2] & 0xff) == 0xff;
                case "image/png" -> header.length >= 8 && (header[0] & 0xff) == 0x89 && header[1] == 0x50 && header[2] == 0x4e && header[3] == 0x47;
                case "image/webp" -> header.length >= 12 && new String(header, 0, 4, StandardCharsets.US_ASCII).equals("RIFF") && new String(header, 8, 4, StandardCharsets.US_ASCII).equals("WEBP");
                case "image/avif" -> header.length >= 12 && new String(header, 4, 4, StandardCharsets.US_ASCII).equals("ftyp") && new String(header, 8, 4, StandardCharsets.US_ASCII).startsWith("avi");
                default -> false;
            };
            if (!valid) throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "The uploaded file content does not match an allowed image format.");

            Path root = root();
            String filename = UUID.randomUUID() + extension;
            Path target = root.resolve(filename).normalize();
            if (!target.startsWith(root)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid file path.");
            try (var input = file.getInputStream()) { Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING); }
            jdbc.update("INSERT INTO marketplace_chat_images(filename,conversation_id,uploader_user_id,content_type) VALUES(?,?,?,?)",
                    filename, conversationId, uid, contentType);
            return Map.of("url", URL_PREFIX + filename);
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Image upload failed.");
        }
    }

    /** True when this image was uploaded by {@code userId} for exactly this conversation. */
    public boolean ownedUpload(String url, long userId, long conversationId) {
        if (url == null || !url.startsWith(URL_PREFIX)) return false;
        String filename = url.substring(URL_PREFIX.length());
        if (!FILENAME.matcher(filename).matches()) return false;
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM marketplace_chat_images WHERE filename=? AND conversation_id=? AND uploader_user_id=?",
                Integer.class, filename, conversationId, userId);
        return count != null && count > 0;
    }

    /** Returns the file only to conversation members who may still see it; every other case is a plain 404. */
    public StoredImage load(String email, String filename) {
        if (!FILENAME.matcher(filename).matches()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        long uid = userId(email);
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT conversation_id,uploader_user_id,content_type FROM marketplace_chat_images WHERE filename=?", filename);
        if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        long conversationId = ((Number) rows.get(0).get("conversation_id")).longValue();
        long uploader = ((Number) rows.get(0).get("uploader_user_id")).longValue();
        if (!isMember(uid, conversationId)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);

        Integer visible = jdbc.queryForObject(
                "SELECT COUNT(*) FROM marketplace_messages m WHERE m.attachment_url=? AND m.conversation_id=? AND m.deleted_at IS NULL " +
                "AND ((m.sender_user_id=? AND m.hidden_for_sender_at IS NULL) OR (m.sender_user_id<>? AND m.hidden_for_recipient_at IS NULL))",
                Integer.class, URL_PREFIX + filename, conversationId, uid, uid);
        boolean sentMessageSeesIt = visible != null && visible > 0;
        // The uploader may preview the picture before pressing send; the other member only once it was actually sent.
        if (!sentMessageSeesIt && uid != uploader) throw new ResponseStatusException(HttpStatus.NOT_FOUND);

        try {
            Path file = root().resolve(filename).normalize();
            if (!file.startsWith(root()) || !Files.isRegularFile(file)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            return new StoredImage(new FileSystemResource(file), (String) rows.get(0).get("content_type"));
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    /** Removes the file and its record (used when a message is unsent and by the cleanup job). */
    public void delete(String url) {
        if (url == null || !url.startsWith(URL_PREFIX)) return;
        String filename = url.substring(URL_PREFIX.length());
        if (!FILENAME.matcher(filename).matches()) return;
        jdbc.update("DELETE FROM marketplace_chat_images WHERE filename=?", filename);
        try { Files.deleteIfExists(root().resolve(filename).normalize()); } catch (IOException ignored) { /* retried by cleanup */ }
    }

    /** Files nobody references any more: never sent, or their message was unsent. */
    public int deleteUnreferenced() {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT ci.filename FROM marketplace_chat_images ci WHERE ci.created_at < DATE_SUB(NOW(6), INTERVAL 1 DAY) " +
                "AND NOT EXISTS (SELECT 1 FROM marketplace_messages m WHERE m.attachment_url=CONCAT('" + URL_PREFIX + "',ci.filename))");
        rows.forEach(row -> delete(URL_PREFIX + row.get("filename")));
        return rows.size();
    }
}
