
package com.electronics.backend.entity;

import com.electronics.backend.enums.PaymentTransactionStatus;
import com.electronics.backend.enums.PaymentTransactionType;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
    name = "payment_transactions",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_payment_transactions_tran_id",
            columnNames = "tran_id"
        ),
        @UniqueConstraint(
            name = "uk_payment_transactions_idempotency",
            columnNames = "idempotency_key"
        )
    },
    indexes = {
        @Index(
            name = "idx_payment_transactions_payment",
            columnList = "payment_id, created_at"
        ),
        @Index(
            name = "idx_payment_transactions_val_id",
            columnList = "val_id"
        ),
        @Index(
            name = "idx_payment_transactions_status",
            columnList = "status"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
public class PaymentTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id", nullable = false)
    private Payment payment;

    @Enumerated(EnumType.STRING)
    @Column(
        name = "transaction_type",
        nullable = false,
        length = 20
    )
    private PaymentTransactionType transactionType;

    @Column(nullable = false, length = 50)
    private String gateway;

    @Column(name = "tran_id", nullable = false, length = 100)
    private String tranId;

    @Column(name = "val_id", length = 100)
    private String valId;

    @Column(name = "gateway_reference", length = 150)
    private String gatewayReference;

    @Column(name = "refund_ref_id", length = 100)
    private String refundRefId;

    @Column(name = "idempotency_key", length = 100)
    private String idempotencyKey;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency = "BDT";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PaymentTransactionStatus status =
        PaymentTransactionStatus.INITIATED;

    @Column(name = "failure_reason", length = 500)
    private String failureReason;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "gateway_response", columnDefinition = "JSON")
    private String gatewayResponse;

    @Column(name = "refund_reason", length = 250)
    private String refundReason;

    @CreationTimestamp
    @Column(
        name = "created_at",
        nullable = false,
        updatable = false
    )
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    // =========================================
    // EMI Request Metadata
    // =========================================

    @Column(name = "emi_enabled", nullable = false)
    private boolean emiEnabled = false;

    @Column(name = "emi_selected_installment")
    private Integer emiSelectedInstallment;

    @Column(name = "emi_max_inst_option")
    private Integer emiMaxInstOption;

    @Column(name = "emi_allow_only", nullable = false)
    private boolean emiAllowOnly = false;


    // =========================================
    // EMI Gateway Verification Metadata
    // =========================================

    @Column(name = "emi_instalment")
    private Integer emiInstalment;

    @Column(name = "emi_amount", precision = 12, scale = 2)
    private BigDecimal emiAmount;

    @Column(name = "emi_description", length = 255)
    private String emiDescription;

    @Column(name = "emi_issuer", length = 150)
    private String emiIssuer;

    @Column(name = "card_issuer", length = 150)
    private String cardIssuer;

    @Column(name = "emi_offer_id")
    private Long emiOfferId;

    @Column(name = "emi_issuer_code_snapshot", length = 40)
    private String emiIssuerCodeSnapshot;

    @Column(name = "emi_issuer_name_snapshot", length = 120)
    private String emiIssuerNameSnapshot;

    @Column(name = "emi_offer_name_snapshot", length = 160)
    private String emiOfferNameSnapshot;

    @Column(name = "emi_issuer_aliases_snapshot", length = 1000)
    private String emiIssuerAliasesSnapshot;
}
