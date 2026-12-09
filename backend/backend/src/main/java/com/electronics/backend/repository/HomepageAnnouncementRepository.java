package com.electronics.backend.repository;

import com.electronics.backend.entity.HomepageAnnouncement;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface HomepageAnnouncementRepository
        extends JpaRepository<HomepageAnnouncement, Long> {

    List<HomepageAnnouncement> findAllByEnabledTrueOrderByIdDesc();

    List<HomepageAnnouncement> findAllByOrderByIdDesc();
}