package com.trading.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Stores the output of the reconciliation engine for each trade.
 * Status indicates match quality; message explains any mismatch.
 */
@Entity
@Table(name = "reconciliation_results", indexes = {
        @Index(name = "idx_recon_trade_id",      columnList = "trade_id"),
        @Index(name = "idx_recon_status",        columnList = "status"),
        @Index(name = "idx_recon_reconciled_at", columnList = "reconciled_at DESC")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReconciliationResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "trade_id", length = 36, nullable = false)
    private String tradeId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 30, nullable = false)
    private ReconciliationStatus status;

    @Column(name = "message", columnDefinition = "TEXT")
    private String message;

    @Column(name = "reconciled_at", nullable = false, updatable = false)
    private LocalDateTime reconciledAt;

    @PrePersist
    protected void onCreate() {
        this.reconciledAt = LocalDateTime.now();
    }

    /** Possible reconciliation outcomes */
    public enum ReconciliationStatus {
        MATCHED,   // Trade data is consistent
        MISMATCH,  // Data discrepancy detected
        MISSING,   // Referenced instrument or trade record not found
        ERROR      // Unexpected error during reconciliation
    }
}
