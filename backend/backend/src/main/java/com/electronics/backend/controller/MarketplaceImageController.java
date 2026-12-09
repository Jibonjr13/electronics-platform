package com.electronics.backend.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/marketplace/images")
@PreAuthorize("hasRole('CUSTOMER')")
public class MarketplaceImageController {
    @Value("${MARKETPLACE_UPLOAD_DIR:uploads/marketplace}")
    private String uploadDirectory;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, String> upload(@AuthenticationPrincipal Jwt jwt,
                                      @RequestPart("file") MultipartFile file) {
        if (jwt == null || file == null || file.isEmpty() || file.getSize() > 5 * 1024 * 1024) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose an image up to 5 MB.");
        }
        String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        String extension = switch (contentType) {
            case "image/jpeg" -> ".jpg";
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            case "image/avif" -> ".avif";
            default -> throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "Only JPG, PNG, WEBP and AVIF images are allowed.");
        };
        try {
            byte[] header;
            try (var probe = file.getInputStream()) { header = probe.readNBytes(16); }
            boolean valid = switch (contentType) {
                case "image/jpeg" -> header.length >= 3 && (header[0] & 0xff) == 0xff && (header[1] & 0xff) == 0xd8 && (header[2] & 0xff) == 0xff;
                case "image/png" -> header.length >= 8 && (header[0] & 0xff) == 0x89 && header[1] == 0x50 && header[2] == 0x4e && header[3] == 0x47;
                case "image/webp" -> header.length >= 12 && new String(header,0,4,java.nio.charset.StandardCharsets.US_ASCII).equals("RIFF") && new String(header,8,4,java.nio.charset.StandardCharsets.US_ASCII).equals("WEBP");
                case "image/avif" -> header.length >= 12 && new String(header,4,4,java.nio.charset.StandardCharsets.US_ASCII).equals("ftyp") && new String(header,8,4,java.nio.charset.StandardCharsets.US_ASCII).startsWith("avi");
                default -> false;
            };
            if (!valid) throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "The uploaded file content does not match an allowed image format.");
            Path root = Paths.get(uploadDirectory).toAbsolutePath().normalize();
            Files.createDirectories(root);
            String filename = UUID.randomUUID() + extension;
            Path target = root.resolve(filename).normalize();
            if (!target.startsWith(root)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid file path.");
            try (var input = file.getInputStream()) {
                Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING);
            }
            return Map.of("url", "/uploads/marketplace/" + filename);
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Marketplace image upload failed.");
        }
    }
}
