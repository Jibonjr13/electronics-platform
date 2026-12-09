package com.electronics.backend.service;

import com.electronics.backend.dto.EmiOfferResponse;
import com.electronics.backend.entity.Category;
import com.electronics.backend.entity.EmiOffer;
import com.electronics.backend.entity.EmiOfferInstallment;
import com.electronics.backend.entity.Product;
import com.electronics.backend.repository.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmiOfferCheckoutPreviewTest {

    @Mock private EmiOfferRepository offerRepository;
    @Mock private UserRepository userRepository;
    @Mock private OrderRepository orderRepository;
    @Mock private OrderItemRepository orderItemRepository;
    @Mock private PaymentRepository paymentRepository;
    @Mock private ProductRepository productRepository;
    @Mock private CategoryRepository categoryRepository;

    @InjectMocks private EmiOfferService service;

    @Test
    void previewReturnsOffersWithServerCalculatedInstallmentQuotes() {
        Category parent = category(10L);
        Category child = category(11L);
        child.setParent(parent);
        Product product = product(100L, child);
        EmiOffer offer = offer(5L);
        offer.setEligibleCategoryIds("10");
        offer.setMinimumAmount(new BigDecimal("1000.00"));
        offer.setInterestRate(new BigDecimal("0.00"));
        addInstallment(offer, 6);

        when(offerRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(offer));

        List<EmiOfferResponse> result = service.eligibleForCheckout(
                new BigDecimal("1200.00"), List.of(product));

        assertEquals(1, result.size());
        assertEquals(6, result.getFirst().installmentQuotes().getFirst().months());
        assertEquals(new BigDecimal("200.00"),
                result.getFirst().installmentQuotes().getFirst().monthlyInstallment());
    }

    @Test
    void previewRejectsMixedBasketWhenEveryItemDoesNotMatchIncludedCategory() {
        Category included = category(10L);
        Category other = category(20L);
        EmiOffer offer = offer(5L);
        offer.setEligibleCategoryIds("10");
        when(offerRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(offer));

        List<EmiOfferResponse> result = service.eligibleForCheckout(
                new BigDecimal("1200.00"),
                List.of(product(100L, included), product(200L, other)));

        assertTrue(result.isEmpty());
    }

    @Test
    void checkoutSelectionLocksOfferAndRejectsUnavailableTenure() {
        Category category = category(10L);
        Product product = product(100L, category);
        EmiOffer offer = offer(5L);
        offer.setMinimumAmount(new BigDecimal("1000.00"));
        addInstallment(offer, 6);
        when(offerRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(offer));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.validateCheckoutSelection(5L, 12,
                        new BigDecimal("1200.00"), List.of(product), LocalDateTime.now()));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(offerRepository).findByIdForUpdate(5L);
    }

    private static EmiOffer offer(Long id) {
        EmiOffer offer = new EmiOffer();
        offer.setId(id);
        offer.setIssuerCode("CITY");
        offer.setIssuerName("City Bank");
        offer.setOfferName("0% EMI");
        offer.setMinimumAmount(new BigDecimal("500.00"));
        offer.setInterestRate(BigDecimal.ZERO);
        offer.setStartsAt(LocalDateTime.now().minusDays(1));
        offer.setEndsAt(LocalDateTime.now().plusDays(1));
        offer.setStatus("ACTIVE");
        offer.setInstallments(new ArrayList<>());
        return offer;
    }

    private static void addInstallment(EmiOffer offer, int months) {
        EmiOfferInstallment installment = new EmiOfferInstallment();
        installment.setOffer(offer);
        installment.setMonths(months);
        offer.getInstallments().add(installment);
    }

    private static Category category(Long id) {
        Category category = new Category();
        category.setId(id);
        return category;
    }

    private static Product product(Long id, Category category) {
        Product product = new Product();
        product.setId(id);
        product.setCategory(category);
        return product;
    }
}
