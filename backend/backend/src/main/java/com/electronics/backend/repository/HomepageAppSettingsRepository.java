package com.electronics.backend.repository;

import com.electronics.backend.entity.HomepageAppSettings;

import org.springframework.data.jpa.repository.JpaRepository;

public interface HomepageAppSettingsRepository
        extends JpaRepository<HomepageAppSettings, Long> {
}