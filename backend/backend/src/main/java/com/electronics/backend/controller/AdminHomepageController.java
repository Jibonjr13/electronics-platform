package com.electronics.backend.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import com.electronics.backend.service.HomepageService;
import static com.electronics.backend.dto.HomepageDtos.*;

@RestController
@RequestMapping("/api/admin/homepage")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminHomepageController {

    private final HomepageService service;

    // =========================
    // Banner Management
    // =========================

    @GetMapping("/banners")
    public List<BannerResponse> banners() {
        return service.allBanners();
    }

    @PostMapping("/banners")
    @ResponseStatus(HttpStatus.CREATED)
    public BannerResponse createBanner(@RequestBody BannerRequest request) {
        return service.saveBanner(null, request);
    }

    @PutMapping("/banners/{id}")
    public BannerResponse updateBanner(
            @PathVariable Long id,
            @RequestBody BannerRequest request
    ) {
        return service.saveBanner(id, request);
    }

    @DeleteMapping("/banners/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteBanner(@PathVariable Long id) {
        service.deleteBanner(id);
    }

    // =========================
    // Announcement Management
    // =========================

    @GetMapping("/announcements")
    public List<AnnouncementResponse> announcements() {
        return service.allAnnouncements();
    }

    @PostMapping("/announcements")
    @ResponseStatus(HttpStatus.CREATED)
    public AnnouncementResponse createAnnouncement(
            @RequestBody AnnouncementRequest request
    ) {
        return service.saveAnnouncement(null, request);
    }

    @PutMapping("/announcements/{id}")
    public AnnouncementResponse updateAnnouncement(
            @PathVariable Long id,
            @RequestBody AnnouncementRequest request
    ) {
        return service.saveAnnouncement(id, request);
    }

    @DeleteMapping("/announcements/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAnnouncement(@PathVariable Long id) {
        service.deleteAnnouncement(id);
    }

    // =========================
    // App Download Management
    // =========================

    @PutMapping("/app-download")
    public AppResponse app(@RequestBody AppRequest request) {
        return service.saveApp(request);
    }

    // =========================
    // Flash Sale Management
    // =========================

    @GetMapping("/flash-sales")
    public List<FlashSaleResponse> flashSales() {
        return service.allFlashSales();
    }

    @PostMapping("/flash-sales")
    @ResponseStatus(HttpStatus.CREATED)
    public FlashSaleResponse createSale(@RequestBody FlashSaleRequest request) {
        return service.saveFlashSale(null, request);
    }

    @PutMapping("/flash-sales/{id}")
    public FlashSaleResponse updateSale(
            @PathVariable Long id,
            @RequestBody FlashSaleRequest request
    ) {
        return service.saveFlashSale(id, request);
    }

    @DeleteMapping("/flash-sales/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteSale(@PathVariable Long id) {
        service.deleteFlashSale(id);
    }
}