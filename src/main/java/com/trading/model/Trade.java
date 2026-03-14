package com.trading.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Trade entity representing a single post-trade record.
 * Each trade must reference a valid instrument (FK enforced).
 * Optimized with composite indexes for analytics queries.
 */
@Entity
@Table(name = "trades", indexes = {
        @Index(name = "idx_trades_instrument_id",       columnList = "instrument_id"),
        @Index(name = "idx_trades_trader_id",           columnList = "trader_id"),
        @Index(name = "idx_trades_timestamp",           columnList = "timestamp DESC"),
        @Index(name = "idx_trades_trade_type",          columnList = "trade_type"),
        @Index(name = "idx_trades_status",              columnList = "status"),
        // Composite index for P&L lookups: instrument + type + time
        @Index(name = "idx_trades_instrument_type_ts",  columnList = "instrument_id, trade_type, timestamp DESC")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Trade {

    @Id
    @Column(name = "trade_id", length = 36)
    private String tradeId; // UUID assigned at ingestion

    // Many trades belong to one instrument (FK: instrument_id)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "instrument_id", nullable = false,
                foreignKey = @ForeignKey(name = "fk_trades_instrument"))
    private Instrument instrument;

    @Column(name = "price", precision = 18, scale = 6, nullable = false)
    @NotNull(message = "Price is required")
    @DecimalMin(value = "0.000001", inclusive = true, message = "Price must be positive")
    private BigDecimal price;

    @Column(name = "quantity", nullable = false)
    @NotNull(message = "Quantity is required")
    @Min(value = 1, message = "Quantity must be at least 1")
    private Integer quantity;

    @Enumerated(EnumType.STRING)
    @Column(name = "trade_type", length = 10, nullable = false)
    @NotNull(message = "Trade type (BUY/SELL) is required")
    private TradeType tradeType;

    @Column(name = "timestamp", nullable = false)
    @NotNull(message = "Trade timestamp is required")
    private LocalDateTime timestamp;

    @Column(name = "trader_id", length = 50, nullable = false)
    @NotBlank(message = "Trader ID is required")
    private String traderId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 20, nullable = false)
    @Builder.Default
    private TradeStatus status = TradeStatus.ACCEPTED;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.status == null) {
            this.status = TradeStatus.ACCEPTED;
        }
    }

    /** Trade direction */
    public enum TradeType {
        BUY, SELL
    }

    /** Trade processing status */
    public enum TradeStatus {
        ACCEPTED,   // Passed validation, stored
        REJECTED,   // Failed validation
        PROCESSED,  // Included in analytics
        RECONCILED  // Matched in reconciliation
    }
}
