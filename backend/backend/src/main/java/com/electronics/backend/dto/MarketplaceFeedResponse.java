package com.electronics.backend.dto;

import java.util.List;

public record MarketplaceFeedResponse(List<MarketplaceListingResponse> items, Long nextCursor, boolean hasMore, long total) {}
