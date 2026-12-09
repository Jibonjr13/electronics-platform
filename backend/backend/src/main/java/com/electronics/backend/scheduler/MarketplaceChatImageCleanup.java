package com.electronics.backend.scheduler;

import com.electronics.backend.service.MarketplaceChatImageService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class MarketplaceChatImageCleanup {
    private final MarketplaceChatImageService images;

    public MarketplaceChatImageCleanup(MarketplaceChatImageService images) { this.images = images; }

    /** Deletes chat images that were uploaded but never sent, or whose message was unsent. */
    @Scheduled(cron = "0 40 3 * * *")
    public void cleanUp() { images.deleteUnreferenced(); }
}
