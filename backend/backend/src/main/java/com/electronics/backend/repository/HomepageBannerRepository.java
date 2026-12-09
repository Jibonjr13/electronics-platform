package com.electronics.backend.repository;

import com.electronics.backend.entity.HomepageBanner;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface HomepageBannerRepository extends JpaRepository<HomepageBanner, Long> {

    List<HomepageBanner> findAllByEnabledTrueOrderByDisplayOrderAsc();

    List<HomepageBanner> findAllByOrderByDisplayOrderAscIdAsc();
}