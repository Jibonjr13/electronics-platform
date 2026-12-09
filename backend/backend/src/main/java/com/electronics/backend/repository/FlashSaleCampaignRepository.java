package com.electronics.backend.repository;

import com.electronics.backend.entity.FlashSaleCampaign;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FlashSaleCampaignRepository
        extends JpaRepository<FlashSaleCampaign, Long> {

    List<FlashSaleCampaign> findAllByOrderByDisplayOrderAscIdDesc();
}