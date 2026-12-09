package com.electronics.backend.service;

import com.electronics.backend.entity.*;
import com.electronics.backend.enums.*;
import com.electronics.backend.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.*;
import java.time.*;
import java.util.*;

import static com.electronics.backend.dto.HomepageDtos.*;

@Service
@RequiredArgsConstructor
@Transactional
public class HomepageService {

    private final HomepageBannerRepository banners;
    private final HomepageAnnouncementRepository announcements;
    private final HomepageAppSettingsRepository appSettings;
    private final FlashSaleCampaignRepository campaigns;
    private final FlashSaleItemRepository items;
    private final ProductRepository products;
    private final ProductDiscountRepository productDiscounts;

    // =========================
    // Public Homepage
    // =========================

    @Transactional(readOnly = true)
    public HomepageResponse publicHome() {
        LocalDateTime now = LocalDateTime.now();

        List<BannerResponse> bs = banners.findAllByEnabledTrueOrderByDisplayOrderAsc()
                .stream()
                .filter(b ->
                        (b.getStartsAt() == null || !now.isBefore(b.getStartsAt()))
                                && (b.getEndsAt() == null || now.isBefore(b.getEndsAt()))
                )
                .map(this::bannerDto)
                .toList();

        AnnouncementResponse a = announcements.findAllByEnabledTrueOrderByIdDesc()
                .stream()
                .filter(x ->
                        (x.getStartsAt() == null || !now.isBefore(x.getStartsAt()))
                                && (x.getEndsAt() == null || now.isBefore(x.getEndsAt()))
                )
                .findFirst()
                .map(this::announcementDto)
                .orElse(null);

        AppResponse app = appSettings.findById(1L)
                .map(this::appDto)
                .orElse(new AppResponse(false, null, null, null, null));

        List<FlashSaleResponse> fs = campaigns.findAllByOrderByDisplayOrderAscIdDesc()
                .stream()
                .filter(c ->
                        "ACTIVE".equals(c.getStatus())
                                && !now.isBefore(c.getStartsAt())
                                && now.isBefore(c.getEndsAt())
                )
                .map(this::flashDto)
                .toList();

        return new HomepageResponse(bs, a, app, fs);
    }

    // =========================
    // Banner Management
    // =========================

    @Transactional(readOnly = true)
    public List<BannerResponse> allBanners() {
        return banners.findAllByOrderByDisplayOrderAscIdAsc()
                .stream()
                .map(this::bannerDto)
                .toList();
    }

    public BannerResponse saveBanner(Long id, BannerRequest r) {
        if (r == null) {
            throw bad("Banner details are required");
        }

        if (r.title() == null || r.title().isBlank()
                || r.desktopImageUrl() == null || r.desktopImageUrl().isBlank()) {
            throw bad("Banner title and desktop image are required");
        }

        if (r.startsAt() != null && r.endsAt() != null
                && !r.endsAt().isAfter(r.startsAt())) {
            throw bad("Banner end must be after start");
        }

        HomepageBanner b = id == null
                ? new HomepageBanner()
                : banners.findById(id)
                        .orElseThrow(() -> missing("Banner not found"));

        b.setTitle(r.title().trim());
        b.setDesktopImageUrl(validTarget(r.desktopImageUrl()));
        b.setMobileImageUrl(validTarget(r.mobileImageUrl()));
        b.setTargetUrl(validTarget(r.targetUrl()));
        b.setDisplayOrder(r.displayOrder() == null ? 0 : r.displayOrder());
        b.setEnabled(!Boolean.FALSE.equals(r.enabled()));
        b.setStartsAt(r.startsAt());
        b.setEndsAt(r.endsAt());

        return bannerDto(banners.save(b));
    }

    public void deleteBanner(Long id) {
        banners.delete(
                banners.findById(id)
                        .orElseThrow(() -> missing("Banner not found"))
        );
    }

    // =========================
    // Announcement Management
    // =========================

    @Transactional(readOnly = true)
    public List<AnnouncementResponse> allAnnouncements() {
        return announcements.findAllByOrderByIdDesc()
                .stream()
                .map(this::announcementDto)
                .toList();
    }

    public AnnouncementResponse saveAnnouncement(Long id, AnnouncementRequest r) {
        if (r == null) {
            throw bad("Announcement details are required");
        }

        if (r.message() == null || r.message().isBlank()
                || r.message().length() > 300) {
            throw bad("Announcement must contain 1-300 characters");
        }

        if (r.startsAt() != null && r.endsAt() != null
                && !r.endsAt().isAfter(r.startsAt())) {
            throw bad("End must be after start");
        }

        HomepageAnnouncement a = id == null
                ? new HomepageAnnouncement()
                : announcements.findById(id)
                        .orElseThrow(() -> missing("Announcement not found"));

        a.setMessage(r.message().trim());
        a.setTargetUrl(validTarget(r.targetUrl()));
        a.setEnabled(!Boolean.FALSE.equals(r.enabled()));
        a.setStartsAt(r.startsAt());
        a.setEndsAt(r.endsAt());

        return announcementDto(announcements.save(a));
    }

    public void deleteAnnouncement(Long id) {
        announcements.delete(
                announcements.findById(id)
                        .orElseThrow(() -> missing("Announcement not found"))
        );
    }

    // =========================
    // App Download Management
    // =========================

    public AppResponse saveApp(AppRequest r) {
        if (r == null) {
            throw bad("App download settings are required");
        }

        HomepageAppSettings a = appSettings.findById(1L)
                .orElseGet(() -> {
                    HomepageAppSettings x = new HomepageAppSettings();
                    x.setId(1L);
                    return x;
                });

        a.setEnabled(Boolean.TRUE.equals(r.enabled()));
        a.setQrImageUrl(validTarget(r.qrImageUrl()));
        a.setPlayStoreUrl(validUrl(r.playStoreUrl()));
        a.setAppStoreUrl(validUrl(r.appStoreUrl()));
        a.setWebAppUrl(validUrl(r.webAppUrl()));

        return appDto(appSettings.save(a));
    }

    // =========================
    // Flash Sale Management
    // =========================

    @Transactional(readOnly = true)
    public List<FlashSaleResponse> allFlashSales() {
        return campaigns.findAllByOrderByDisplayOrderAscIdDesc()
                .stream()
                .map(this::flashDto)
                .toList();
    }

    public FlashSaleResponse saveFlashSale(Long id, FlashSaleRequest r) {
        if (r == null) {
            throw bad("Flash-sale details are required");
        }

        if (r.name() == null || r.name().isBlank()
                || r.startsAt() == null || r.endsAt() == null
                || !r.endsAt().isAfter(r.startsAt())) {
            throw bad("Name and valid campaign dates are required");
        }

        String status = r.status() == null
                ? "DRAFT"
                : r.status().toUpperCase(Locale.ROOT);

        if (!Set.of("DRAFT", "ACTIVE", "PAUSED", "ENDED").contains(status)) {
            throw bad("Invalid campaign status");
        }

        FlashSaleCampaign c = id == null
                ? new FlashSaleCampaign()
                : campaigns.findById(id)
                        .orElseThrow(() -> missing("Campaign not found"));

        c.setName(r.name().trim());
        c.setDescription(r.description());
        c.setStartsAt(r.startsAt());
        c.setEndsAt(r.endsAt());
        c.setStatus(status);
        c.setDisplayOrder(r.displayOrder() == null ? 0 : r.displayOrder());

        c = campaigns.save(c);

        if (r.items() != null) {
            if (r.items().stream().anyMatch(
                    item -> item == null || item.productId() == null
            )) {
                throw bad("Every flash-sale item must include a product");
            }

            List<Long> lockIds = r.items()
                    .stream()
                    .map(FlashSaleItemRequest::productId)
                    .distinct()
                    .sorted()
                    .toList();

            Map<Long, Product> lockedProducts = new HashMap<>();

            for (Long productId : lockIds) {
                lockedProducts.put(
                        productId,
                        products.findByIdForUpdate(productId)
                                .orElseThrow(() -> missing("Product not found: " + productId))
                );
            }

            Map<Long, FlashSaleItem> existing = new HashMap<>();

            items.findAllByCampaign_Id(c.getId())
                    .forEach(i -> existing.put(i.getProduct().getId(), i));

            Set<Long> seen = new HashSet<>();

            for (FlashSaleItemRequest ir : r.items()) {
                if (ir.productId() == null || ir.salePrice() == null
                        || ir.salePrice().signum() < 0
                        || ir.quantityLimit() == null
                        || ir.quantityLimit() < 1) {
                    throw bad(
                            "Each flash-sale item needs product, valid sale price and positive quantity limit"
                    );
                }

                if (!seen.add(ir.productId())) {
                    throw bad("Duplicate product in campaign");
                }

                Product p = lockedProducts.get(ir.productId());

                if ("ACTIVE".equals(status)
                        && items.countOverlappingActiveCampaign(
                                p.getId(),
                                c.getId() == null ? 0L : c.getId(),
                                r.startsAt(),
                                r.endsAt()
                        ) > 0) {
                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "This product already belongs to another overlapping active flash sale: "
                                    + p.getName()
                    );
                }

                if (!p.isActive()) {
                    throw bad(
                            "Inactive products cannot be added to a flash sale: "
                                    + p.getName()
                    );
                }

                if (p.getPrice() == null
                        || ir.salePrice().compareTo(p.getPrice()) >= 0) {
                    throw bad(
                            "Flash-sale price must be lower than regular product price: "
                                    + p.getName()
                    );
                }

                FlashSaleItem i = existing.remove(ir.productId());

                if (i == null) {
                    i = new FlashSaleItem();
                    i.setCampaign(c);
                    i.setProduct(p);
                }

                if (ir.quantityLimit() < i.getReservedQuantity() + i.getSoldQuantity()) {
                    throw bad(
                            "Quantity limit cannot be lower than already reserved/sold quantity"
                    );
                }

                i.setSalePrice(
                        ir.salePrice().setScale(2, RoundingMode.HALF_UP)
                );

                i.setQuantityLimit(ir.quantityLimit());

                items.save(i);
            }

            for (FlashSaleItem old : existing.values()) {
                if (old.getReservedQuantity() > 0 || old.getSoldQuantity() > 0) {
                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "A flash-sale product with reserved or sold quantity cannot be removed: "
                                    + old.getProduct().getName()
                    );
                }

                items.delete(old);
            }
        }

        return flashDto(c);
    }

    public void deleteFlashSale(Long id) {
        FlashSaleCampaign c = campaigns.findById(id)
                .orElseThrow(() -> missing("Campaign not found"));

        if (items.findAllByCampaign_Id(id)
                .stream()
                .anyMatch(i -> i.getReservedQuantity() > 0 || i.getSoldQuantity() > 0)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Campaign has reserved or sold items and cannot be deleted"
            );
        }

        campaigns.delete(c);
    }

    // =========================
    // DTO Mapping
    // =========================

    private BannerResponse bannerDto(HomepageBanner b) {
        return new BannerResponse(
                b.getId(),
                b.getTitle(),
                b.getDesktopImageUrl(),
                b.getMobileImageUrl(),
                b.getTargetUrl(),
                b.getDisplayOrder(),
                b.isEnabled(),
                b.getStartsAt(),
                b.getEndsAt()
        );
    }

    private AnnouncementResponse announcementDto(HomepageAnnouncement a) {
        return new AnnouncementResponse(
                a.getId(),
                a.getMessage(),
                a.getTargetUrl(),
                a.isEnabled(),
                a.getStartsAt(),
                a.getEndsAt()
        );
    }

    private AppResponse appDto(HomepageAppSettings a) {
        return new AppResponse(
                a.isEnabled(),
                a.getQrImageUrl(),
                a.getPlayStoreUrl(),
                a.getAppStoreUrl(),
                a.getWebAppUrl()
        );
    }

    private FlashSaleResponse flashDto(FlashSaleCampaign c) {
        List<FlashSaleItem> saleItems = items.findAllByCampaign_Id(c.getId());

        Map<Long, ProductDiscount> discounts = new HashMap<>();

        List<Long> productIds = saleItems.stream()
                .map(i -> i.getProduct().getId())
                .toList();

        if (!productIds.isEmpty()) {
            productDiscounts.findActiveDiscounts(
                    productIds,
                    DiscountStatus.ENABLED,
                    LocalDateTime.now()
            ).forEach(d -> discounts.put(d.getProduct().getId(), d));
        }

        List<FlashSaleItemResponse> list = saleItems.stream()
                .map(i -> {
                    int remaining = Math.max(
                            0,
                            i.getQuantityLimit()
                                    - i.getSoldQuantity()
                                    - i.getReservedQuantity()
                    );

                    BigDecimal effective = i.getSalePrice();

                    ProductDiscount d = discounts.get(i.getProduct().getId());

                    if (d != null && i.getProduct().getPrice() != null) {
                        BigDecimal cut = d.getDiscountType() == DiscountType.PERCENTAGE
                                ? i.getProduct().getPrice()
                                        .multiply(d.getDiscountValue())
                                        .divide(
                                                new BigDecimal("100"),
                                                2,
                                                RoundingMode.HALF_UP
                                        )
                                : d.getDiscountValue();

                        BigDecimal discountPrice = i.getProduct().getPrice()
                                .subtract(cut)
                                .max(BigDecimal.ZERO);

                        if (discountPrice.compareTo(effective) < 0) {
                            effective = discountPrice;
                        }
                    }

                    int pct = i.getProduct().getPrice() == null
                            || i.getProduct().getPrice().signum() == 0
                            ? 0
                            : i.getProduct().getPrice()
                                    .subtract(effective)
                                    .multiply(BigDecimal.valueOf(100))
                                    .divide(
                                            i.getProduct().getPrice(),
                                            0,
                                            RoundingMode.HALF_UP
                                    )
                                    .intValue();

                    return new FlashSaleItemResponse(
                            i.getId(),
                            i.getProduct().getId(),
                            i.getProduct().getName(),
                            i.getProduct().getImageUrl(),
                            i.getProduct().getPrice(),
                            i.getSalePrice(),
                            effective,
                            i.getQuantityLimit(),
                            i.getSoldQuantity(),
                            remaining,
                            pct,
                            i.getProduct().getStockQuantity(),
                            i.getProduct().isActive()
                    );
                })
                .toList();

        return new FlashSaleResponse(
                c.getId(),
                c.getName(),
                c.getDescription(),
                c.getStartsAt(),
                c.getEndsAt(),
                c.getStatus(),
                c.getDisplayOrder(),
                list
        );
    }

    // =========================
    // Validation Helpers
    // =========================

    private String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private String validTarget(String s) {
        String v = blank(s);

        if (v != null
                && !(v.startsWith("/") && !v.startsWith("//"))
                && !v.matches("^https?://.{3,}$")) {
            throw bad(
                    "Destination must be a relative path or an http/https URL"
            );
        }

        return v;
    }

    private String validUrl(String s) {
        String v = blank(s);

        if (v != null && !v.matches("^https?://.{3,}$")) {
            throw bad("URLs must use http or https");
        }

        return v;
    }

    private ResponseStatusException bad(String s) {
        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                s
        );
    }

    private ResponseStatusException missing(String s) {
        return new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                s
        );
    }
}