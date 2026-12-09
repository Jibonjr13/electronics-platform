package com.electronics.backend.controller;

import com.electronics.backend.service.HomepageService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import static com.electronics.backend.dto.HomepageDtos.*;

@RestController
@RequestMapping("/api/homepage")
@RequiredArgsConstructor
public class HomepageController {

    private final HomepageService service;

    @GetMapping
    public HomepageResponse get() {
        return service.publicHome();
    }
}