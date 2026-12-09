package com.electronics.backend.repository;

import com.electronics.backend.entity.ChatbotSupportTicket;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ChatbotSupportTicketRepository
        extends JpaRepository<ChatbotSupportTicket, Long> {

    @Query("select t from ChatbotSupportTicket t join fetch t.customer order by t.createdAt desc")
    List<ChatbotSupportTicket> findAllWithCustomerByOrderByCreatedAtDesc();

    List<ChatbotSupportTicket> findAllByCustomer_IdOrderByCreatedAtDesc(Long customerId);
}