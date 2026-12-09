
package com.electronics.backend.service;

import com.electronics.backend.dto.*;
import com.electronics.backend.entity.*;
import com.electronics.backend.repository.*;
import com.electronics.backend.enums.AccountStatus;

import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.jdbc.core.RowMapper;

import java.math.BigDecimal;
import java.net.URI;
import java.util.List;

@Service
public class MarketplaceService {

    private final MarketplaceListingRepository listings;
    private final MarketplaceCategoryRepository categories;
    private final MarketplaceSavedListingRepository saved;
    private final UserRepository users;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;
    private final AppNotificationService notifications;

    public MarketplaceService(
            MarketplaceListingRepository listings,
            MarketplaceCategoryRepository categories,
            MarketplaceSavedListingRepository saved,
            UserRepository users,
            org.springframework.jdbc.core.JdbcTemplate jdbc,
            AppNotificationService notifications) {

        this.listings = listings;
        this.categories = categories;
        this.saved = saved;
        this.users = users;
        this.jdbc = jdbc;
        this.notifications = notifications;
    }

    @Transactional(readOnly = true)
    public List<MarketplaceCategory> getCategories() {
        return categories.findAllByActiveTrueOrderBySortOrderAscNameAsc();
    }

    @Transactional(readOnly = true)
    public MarketplaceFeedResponse feed(
            String viewerEmail,
            Long cursor,
            String category,
            String keyword,
            String location,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Double latitude,
            Double longitude,
            Double radiusKm,
            String condition,
            String sort,
            int requestedSize) {

        if ((minPrice != null && minPrice.signum() < 0)
                || (maxPrice != null && maxPrice.signum() < 0)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Price filters cannot be negative.");
        }

        if (minPrice != null && maxPrice != null
                && minPrice.compareTo(maxPrice) > 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Minimum price cannot exceed maximum price.");
        }

        if ((latitude == null) != (longitude == null)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Both latitude and longitude are required.");
        }

        if (latitude != null
                && (latitude < -90 || latitude > 90
                || longitude < -180 || longitude > 180)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid coordinates.");
        }

        if (radiusKm != null && (radiusKm <= 0 || radiusKm > 500)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Radius must be between 1 and 500 km.");
        }

        int size = Math.max(1, Math.min(requestedSize, 30));

        String safeCategory = normalize(category);
        String safeKeyword = normalize(keyword);
        String safeLocation = normalize(location);

        Long excludeSellerId = viewerEmail == null
                ? null
                : users.findByEmail(viewerEmail)
                    .map(User::getId)
                    .orElse(null);

        String safeCondition = normalize(condition);
        if (safeCondition != null) {
            safeCondition = safeCondition.toUpperCase(java.util.Locale.ROOT);
            if (!safeCondition.equals("NEW") && !safeCondition.equals("USED")) {
                safeCondition = null;
            }
        }
        String safeSort = sort == null ? "recommended" : sort.trim().toLowerCase(java.util.Locale.ROOT);
        double radius = radiusKm == null ? 25.0 : radiusKm;

        long total = listings.countPublicFeed(
                excludeSellerId, safeCategory, safeCondition, safeKeyword, safeLocation,
                minPrice, maxPrice, latitude, longitude, radius);

        List<MarketplaceListing> page;
        Long nextCursor;
        boolean hasMore;

        if (safeSort.equals("price_asc") || safeSort.equals("price_desc")) {
            // Offset pagination: the cursor carries the zero-based page index.
            int pageIndex = cursor == null ? 0 : (int) Math.max(0, Math.min(cursor, 10_000));
            org.springframework.data.domain.Pageable pageable = PageRequest.of(pageIndex, size);
            org.springframework.data.domain.Page<MarketplaceListing> result = safeSort.equals("price_asc")
                    ? listings.findPublicFeedPriceAsc(excludeSellerId, safeCategory, safeCondition, safeKeyword,
                            safeLocation, minPrice, maxPrice, latitude, longitude, radius, pageable)
                    : listings.findPublicFeedPriceDesc(excludeSellerId, safeCategory, safeCondition, safeKeyword,
                            safeLocation, minPrice, maxPrice, latitude, longitude, radius, pageable);
            page = result.getContent();
            hasMore = result.hasNext();
            nextCursor = hasMore ? (long) pageIndex + 1 : null;
        } else {
            List<MarketplaceListing> rows = listings.findPublicFeed(
                    cursor, excludeSellerId, safeCategory, safeCondition, safeKeyword, safeLocation,
                    minPrice, maxPrice, latitude, longitude, radius,
                    PageRequest.of(0, size + 1));
            hasMore = rows.size() > size;
            page = hasMore ? rows.subList(0, size) : rows;
            nextCursor = hasMore && !page.isEmpty() ? page.get(page.size() - 1).getId() : null;
        }

        // "recommended" re-ranks the page by the viewer's interests; every explicit sort is left untouched.
        List<MarketplaceListing> ranked = safeSort.equals("recommended") ? personalize(page, viewerEmail) : page;

        List<MarketplaceListingResponse> items = ranked.stream()
                .map(MarketplaceListingResponse::from)
                .toList();

        return new MarketplaceFeedResponse(items, nextCursor, hasMore, total);
    }

    private List<MarketplaceListing> personalize(
            List<MarketplaceListing> page,
            String viewerEmail) {

        if (page.size() < 2) {
            return page;
        }

        Long viewerId = viewerEmail == null
                ? null
                : users.findByEmail(viewerEmail)
                    .map(User::getId)
                    .orElse(null);

        java.util.Map<Long, Integer> interests =
                new java.util.HashMap<>();

        if (viewerId != null) {
            jdbc.query(
                    "SELECT category_id, SUM(CASE activity_type " +
                    "WHEN 'SAVE' THEN 5 WHEN 'MESSAGE' THEN 6 " +
                    "WHEN 'INQUIRY' THEN 6 WHEN 'VIEW' THEN 2 " +
                    "ELSE 1 END) score " +
                    "FROM marketplace_user_activity " +
                    "WHERE user_id=? " +
                    "AND created_at >= DATE_SUB(NOW(), INTERVAL 90 DAY) " +
                    "AND category_id IS NOT NULL " +
                    "GROUP BY category_id",
                    rs -> {
                        interests.put(
                                rs.getLong("category_id"),
                                rs.getInt("score"));
                    },
                    viewerId);
        }

        java.util.Set<Long> ids = page.stream()
                .map(MarketplaceListing::getId)
                .collect(java.util.stream.Collectors.toSet());

        String marks = String.join(
                ",",
                java.util.Collections.nCopies(ids.size(), "?"));

        java.util.Map<Long, long[]> engagement =
                new java.util.HashMap<>();

        jdbc.query(
                "SELECT l.id, " +
                "(SELECT COUNT(*) FROM marketplace_saved_listings s " +
                "WHERE s.listing_id=l.id) saves, " +
                "(SELECT COUNT(*) FROM marketplace_conversations c " +
                "WHERE c.listing_id=l.id) messages " +
                "FROM marketplace_listings l " +
                "WHERE l.id IN (" + marks + ")",
                rs -> {
                    engagement.put(
                            rs.getLong("id"),
                            new long[]{
                                    rs.getLong("saves"),
                                    rs.getLong("messages")
                            });
                },
                ids.toArray());

        java.util.Map<Long, Double> scores =
                new java.util.HashMap<>();

        for (MarketplaceListing listing : page) {

            long ageHours = Math.max(
                    0,
                    java.time.Duration.between(
                            listing.getCreatedAt(),
                            java.time.LocalDateTime.now()
                    ).toHours());

            long[] counts = engagement.getOrDefault(
                    listing.getId(),
                    new long[]{0, 0});

            double interest =
                    interests.getOrDefault(
                            listing.getCategory().getId(), 0) * 1.8;

            double freshness =
                    Math.max(0, 48 - ageHours) / 4.0;

            double engagementScore = Math.min(
                    30,
                    counts[0] * 2.0
                    + counts[1] * 3.0
                    + Math.min(10, listing.getViewCount() / 10.0));

            scores.put(
                    listing.getId(),
                    interest
                    + freshness
                    + engagementScore
                    + (listing.getSeller().getCreatedAt() != null
                    && listing.getSeller().getCreatedAt().isAfter(
                            java.time.LocalDateTime.now().minusDays(30))
                            ? 4 : 0));
        }

        java.util.List<MarketplaceListing> sorted =
                new java.util.ArrayList<>(page);

        sorted.sort(
                java.util.Comparator
                        .<MarketplaceListing>comparingDouble(
                                l -> scores.getOrDefault(l.getId(), 0d))
                        .reversed()
                        .thenComparing(
                                MarketplaceListing::getCreatedAt,
                                java.util.Comparator.reverseOrder())
                        .thenComparing(
                                MarketplaceListing::getId,
                                java.util.Comparator.reverseOrder()));

        java.util.List<MarketplaceListing> diverse =
                new java.util.ArrayList<>();

        java.util.List<MarketplaceListing> deferred =
                new java.util.ArrayList<>();

        java.util.Map<Long, Integer> sellerCounts =
                new java.util.HashMap<>();

        java.util.Map<Long, Integer> categoryCounts =
                new java.util.HashMap<>();

        for (MarketplaceListing listing : sorted) {

            int sellerCount = sellerCounts.getOrDefault(
                    listing.getSeller().getId(), 0);

            int categoryCount = categoryCounts.getOrDefault(
                    listing.getCategory().getId(), 0);

            if (sellerCount >= 2
                    || categoryCount >= Math.max(3, page.size() / 2)) {

                deferred.add(listing);

            } else {

                diverse.add(listing);

                sellerCounts.merge(
                        listing.getSeller().getId(), 1, Integer::sum);

                categoryCounts.merge(
                        listing.getCategory().getId(), 1, Integer::sum);
            }
        }

        diverse.addAll(deferred);

        return diverse;
    }

    @Transactional
    public MarketplaceListingResponse getListing(Long id) {

        MarketplaceListing listing = listings.findPublicById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Listing not found."));

        listing.setViewCount(listing.getViewCount() + 1);

        return MarketplaceListingResponse.from(listing);
    }

    @Transactional
    public MarketplaceListingResponse create(
            String email,
            MarketplaceListingRequest request) {

        User seller = activeCustomer(email);

        MarketplaceCategory category = categories.findById(
                request.categoryId())
                .filter(MarketplaceCategory::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Please choose a valid category."));

        validateImages(request);

        MarketplaceListing listing = new MarketplaceListing();

        listing.setSeller(seller);
        listing.setCategory(category);

        apply(listing, request);

        listing.setStatus("ACTIVE");

        listing.setExpiresAt(
                java.time.LocalDateTime.now().plusDays(30));

        return MarketplaceListingResponse.from(
                listings.save(listing));
    }

    @Transactional
    public MarketplaceListingResponse update(
            String email,
            Long id,
            MarketplaceListingRequest request) {

        User seller = activeCustomer(email);

        MarketplaceListing listing = owned(id, seller.getId());

        if (!List.of("ACTIVE", "HIDDEN").contains(
                listing.getStatus())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only active or hidden listings can be edited.");
        }

        MarketplaceCategory category = categories.findById(
                request.categoryId())
                .filter(MarketplaceCategory::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Please choose a valid category."));

        validateImages(request);

        listing.setCategory(category);

        apply(listing, request);

        return MarketplaceListingResponse.from(listing);
    }

    @Transactional(readOnly = true)
    public List<MarketplaceListingResponse> myListings(String email) {

        User user = activeCustomer(email);

        return listings.findSellerListings(
                user.getId(),
                PageRequest.of(0, 100))
                .stream()
                .map(MarketplaceListingResponse::from)
                .toList();
    }

    @Transactional
    public MarketplaceListingResponse changeStatus(
            String email,
            Long id,
            String requestedStatus) {

        User user = activeCustomer(email);

        MarketplaceListing listing = owned(id, user.getId());

        String status = requestedStatus == null
                ? ""
                : requestedStatus.trim().toUpperCase();

        if (!List.of("ACTIVE", "SOLD", "HIDDEN").contains(status)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unsupported listing status.");
        }

        if (List.of(
                "SOLD",
                "DELETED",
                "REMOVED",
                "EXPIRED"
        ).contains(listing.getStatus())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This listing can no longer be changed.");
        }

        listing.setStatus(status);

        if ("ACTIVE".equals(status)) {
            listing.setExpiresAt(
                    java.time.LocalDateTime.now().plusDays(30));
        }

        if ("SOLD".equals(status)) {

            // Explicit RowMapper resolves JdbcTemplate overload ambiguity.
            RowMapper<Long> buyerIdMapper =
                    (rs, rowNum) -> rs.getLong("buyer_user_id");

            List<Long> buyerIds = jdbc.query(
                    "SELECT DISTINCT buyer_user_id " +
                    "FROM marketplace_conversations " +
                    "WHERE listing_id=?",
                    buyerIdMapper,
                    id
            );

            for (Long buyerId : buyerIds) {

                notifications.createInAppOnly(
                        buyerId,
                        user.getId(),
                        "MARKETPLACE_LISTING_SOLD",
                        "Listing marked as sold",
                        "A listing you contacted the seller about " +
                        "has been marked sold.",
                        "/marketplace/listing/" + id,
                        null
                );
            }
        }

        return MarketplaceListingResponse.from(listing);
    }

    @Transactional
    public MarketplaceListingResponse renew(
            String email,
            Long id) {

        User user = activeCustomer(email);

        MarketplaceListing listing = owned(id, user.getId());

        if (!"EXPIRED".equals(listing.getStatus())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only expired listings can be renewed.");
        }

        listing.setStatus("ACTIVE");

        listing.setRenewedAt(
                java.time.LocalDateTime.now());

        listing.setExpiresAt(
                java.time.LocalDateTime.now().plusDays(30));

        return MarketplaceListingResponse.from(listing);
    }

    @Transactional
    public void delete(String email, Long id) {

        User user = activeCustomer(email);

        MarketplaceListing listing = owned(id, user.getId());

        if (List.of("REMOVED", "DELETED").contains(
                listing.getStatus())) {
            return;
        }

        listing.setStatus("DELETED");
    }

    @Transactional
    public void saveListing(String email, Long id) {

        User user = activeCustomer(email);

        MarketplaceListing listing = listings.findPublicById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Listing not found."));

        if (saved.existsByUserIdAndListingId(user.getId(), id)) {
            return;
        }

        MarketplaceSavedListing row =
                new MarketplaceSavedListing();

        row.setUser(user);
        row.setListing(listing);

        saved.save(row);

        notifications.createInAppOnly(
                listing.getSeller().getId(),
                user.getId(),
                "MARKETPLACE_LISTING_SAVED",
                "Your listing was saved",
                "Someone saved your Marketplace listing.",
                "/marketplace/listing/" + listing.getId(),
                null);
    }

    @Transactional
    public void unsaveListing(String email, Long id) {

        User user = activeCustomer(email);

        saved.findByUserIdAndListingId(user.getId(), id)
                .ifPresent(saved::delete);
    }

    @Transactional(readOnly = true)
    public List<MarketplaceListingResponse> savedListings(
            String email) {

        User user = activeCustomer(email);

        return saved.findSavedByUser(
                user.getId(),
                PageRequest.of(0, 100))
                .stream()
                .map(row -> MarketplaceListingResponse.from(
                        row.getListing()))
                .toList();
    }

    private User activeCustomer(String email) {

        User user = users.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED));

        if (user.getAccountStatus() != AccountStatus.ACTIVE
                || user.isMarketplaceRestricted()
                || user.getRoles().stream().noneMatch(
                        role -> "CUSTOMER".equals(role.getName()))) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "An active customer account is required.");
        }

        return user;
    }

    private MarketplaceListing owned(
            Long id,
            Long userId) {

        return listings.findOwnedListing(id, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Listing not found."));
    }

    private void apply(
            MarketplaceListing listing,
            MarketplaceListingRequest request) {

        if ((request.latitude() == null)
                != (request.longitude() == null)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Both listing coordinates are required.");
        }

        listing.setTitle(request.title().trim());

        listing.setDescription(request.description().trim());

        listing.setPrice(request.price());

        listing.setCondition(
                request.condition().trim().toUpperCase());

        java.util.List<String> urls =
                request.imageUrls() == null
                || request.imageUrls().isEmpty()

                ? (blankToNull(request.imageUrl()) == null
                    ? java.util.List.of()
                    : java.util.List.of(request.imageUrl().trim()))

                : request.imageUrls().stream()
                    .filter(java.util.Objects::nonNull)
                    .map(String::trim)
                    .filter(v -> !v.isBlank())
                    .distinct()
                    .toList();

        listing.getImages().clear();

        for (int i = 0; i < urls.size(); i++) {

            MarketplaceListingImage image =
                    new MarketplaceListingImage();

            image.setListing(listing);
            image.setImageUrl(urls.get(i));
            image.setSortOrder(i);

            listing.getImages().add(image);
        }

        listing.setImageUrl(
                urls.isEmpty() ? null : urls.get(0));

        listing.setCity(request.city().trim());

        listing.setDistrict(request.district().trim());

        listing.setDivision(blankToNull(request.division()));

        listing.setLatitude(request.latitude());

        listing.setLongitude(request.longitude());

        listing.setCountry("Bangladesh");
    }

    private void validateImages(
            MarketplaceListingRequest request) {

        java.util.List<String> urls =
                request.imageUrls() == null
                ? java.util.List.of()
                : request.imageUrls();

        if (urls.size() > 10) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Maximum 10 images are allowed.");
        }

        urls.forEach(this::validateImageUrl);

        validateImageUrl(request.imageUrl());
    }

    private void validateImageUrl(String value) {

        if (value == null || value.isBlank()) {
            return;
        }

        try {

            String candidate = value.trim();

            if (candidate.matches(
                    "^/uploads/marketplace/[a-fA-F0-9-]{36}\\.(jpg|png|webp|avif)$")) {
                return;
            }

            URI uri = URI.create(candidate);

            if (!List.of("http", "https").contains(uri.getScheme())
                    || uri.getHost() == null
                    || candidate.length() > 1000) {

                throw new IllegalArgumentException();
            }

        } catch (IllegalArgumentException ex) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Image must be a valid HTTP or HTTPS URL.");
        }
    }

    private String normalize(String value) {

        if (value == null || value.isBlank()) {
            return null;
        }

        String trimmed = value.trim();

        return trimmed.length() > 120
                ? trimmed.substring(0, 120)
                : trimmed;
    }

    private String blankToNull(String value) {

        return value == null || value.isBlank()
                ? null
                : value.trim();
    }
}
