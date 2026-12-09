package com.electronics.backend.config;

import org.junit.jupiter.api.Test;

import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SslCommerzPropertiesTest {

    private SslCommerzProperties createProperties(
            boolean emiEnabled,
            BigDecimal minimumAmount,
            int maxInstallment,
            List<Integer> allowedInstallments,
            boolean emiAllowOnly
    ) {

        return new SslCommerzProperties(
                "https://sandbox.sslcommerz.com",
                "test-store",
                "test-password",
                "https://backend.example.com",
                emiEnabled,
                minimumAmount,
                maxInstallment,
                allowedInstallments,
                emiAllowOnly
        );
    }

    @Test
    void shouldAllowEmiDisabledConfiguration() {

        SslCommerzProperties properties = createProperties(
                false,
                BigDecimal.ZERO,
                0,
                List.of(),
                false
        );

        assertFalse(properties.emiEnabled());
        assertEquals(BigDecimal.ZERO, properties.emiMinimumAmount());
        assertTrue(properties.emiAllowedInstallments().isEmpty());
    }

    @Test
    void shouldAcceptValidEmiConfiguration() {

        SslCommerzProperties properties = createProperties(
                true,
                new BigDecimal("50000.00"),
                12,
                List.of(3, 6, 9, 12),
                false
        );

        assertTrue(properties.emiEnabled());
        assertEquals(4, properties.emiAllowedInstallments().size());
    }

    @Test
    void shouldRejectEmiWithoutMinimumAmount() {

        assertThrows(
                IllegalArgumentException.class,
                () -> createProperties(
                        true,
                        BigDecimal.ZERO,
                        12,
                        List.of(3, 6, 12),
                        false
                )
        );
    }

    @Test
    void shouldRejectDuplicateInstallments() {

        assertThrows(
                IllegalArgumentException.class,
                () -> createProperties(
                        true,
                        new BigDecimal("50000"),
                        12,
                        List.of(3, 6, 6, 12),
                        false
                )
        );
    }

    @Test
    void shouldRejectInstallmentGreaterThanMaximum() {

        assertThrows(
                IllegalArgumentException.class,
                () -> createProperties(
                        true,
                        new BigDecimal("50000"),
                        9,
                        List.of(3, 6, 12),
                        false
                )
        );
    }

    @Test
    void shouldRejectEmiOnlyWhenEmiIsDisabled() {

        assertThrows(
                IllegalArgumentException.class,
                () -> createProperties(
                        false,
                        BigDecimal.ZERO,
                        0,
                        List.of(),
                        true
                )
        );
    }

    @Test
    void shouldBindCommaSeparatedInstallments() {

        Map<String, Object> values = Map.of(
                "payment.sslcommerz.emi-enabled", "true",
                "payment.sslcommerz.emi-minimum-amount", "50000.00",
                "payment.sslcommerz.emi-max-installment-option", "12",
                "payment.sslcommerz.emi-allowed-installments", "3,6,9,12",
                "payment.sslcommerz.emi-allow-only", "false"
        );

        Binder binder = new Binder(
                new MapConfigurationPropertySource(values)
        );

        SslCommerzProperties properties = binder.bind(
                "payment.sslcommerz",
                Bindable.of(SslCommerzProperties.class)
        ).get();

        assertEquals(
                List.of(3, 6, 9, 12),
                properties.emiAllowedInstallments()
        );
    }

    @Test
    void shouldKeepAllowedInstallmentsImmutable() {

        SslCommerzProperties properties = createProperties(
                true,
                new BigDecimal("50000"),
                12,
                List.of(3, 6, 12),
                false
        );

        assertThrows(
                UnsupportedOperationException.class,
                () -> properties.emiAllowedInstallments().add(9)
        );
    }
}