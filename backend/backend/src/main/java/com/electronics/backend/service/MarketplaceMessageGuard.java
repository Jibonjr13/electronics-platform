package com.electronics.backend.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Server-side safety checks for Marketplace chat text. It is deliberately simple and predictable:
 * it cleans characters that are used to spoof or hide content, rejects script-style links, and rejects
 * messages containing terms the operator lists in {@code app.marketplace.blocked-terms}.
 * It does not limit how often people may write.
 */
@Component
public class MarketplaceMessageGuard {

    // Control characters (except newline/tab), zero-width characters and bidirectional overrides.
    private static final Pattern INVISIBLE = Pattern.compile("[\\p{Cc}&&[^\\n\\t]\\u200B-\\u200F\\u202A-\\u202E\\u2060-\\u2064\\u2066-\\u2069\\uFEFF]");
    private static final Pattern DANGEROUS_SCHEME = Pattern.compile("(?i)\\b(?:javascript|vbscript|data\\s*:\\s*text/html)\\s*:");

    private final List<String> blockedTerms;

    public MarketplaceMessageGuard(@Value("${app.marketplace.blocked-terms:}") String blockedTerms) {
        this.blockedTerms = Arrays.stream(blockedTerms.split(","))
                .map(term -> term.trim().toLowerCase(Locale.ROOT))
                .filter(term -> !term.isEmpty())
                .toList();
    }

    /** Returns the cleaned text or throws 400 when the message must not be sent. */
    public String clean(String text) {
        if (text == null) return "";
        String cleaned = INVISIBLE.matcher(Normalizer.normalize(text, Normalizer.Form.NFC)).replaceAll("").trim();
        if (DANGEROUS_SCHEME.matcher(cleaned).find()) reject();
        String comparable = cleaned.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        for (String term : blockedTerms) {
            if (comparable.contains(term)) reject();
        }
        return cleaned;
    }

    private void reject() {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This message goes against our community guidelines.");
    }
}
