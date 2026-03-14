package com.trading.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Instrument entity representing financial instrument reference data.
 * This is the parent entity; trades reference instruments via FK.
 */
@Entity
@Table(name = "instruments", indexes = {
        @Index(name = "idx_instruments_symbol",   columnList = "symbol"),
        @Index(name = "idx_instruments_exchange",  columnList = "exchange"),
        @Index(name = "idx_instruments_sector",    columnList = "sector")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Instrument {

    @Id
    @Column(name = "instrument_id", length = 20)
    @NotBlank(message = "Instrument ID is required")
    private String instrumentId;

    @Column(name = "symbol", length = 20, nullable = false, unique = true)
    @NotBlank(message = "Symbol is required")
    @Size(max = 20, message = "Symbol must not exceed 20 characters")
    private String symbol;

    @Column(name = "exchange", length = 50, nullable = false)
    @NotBlank(message = "Exchange is required")
    private String exchange;

    @Column(name = "sector", length = 50, nullable = false)
    @NotBlank(message = "Sector is required")
    private String sector;

    @Column(name = "currency", length = 10, nullable = false)
    @NotBlank(message = "Currency is required")
    private String currency;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    @UpdateTimestamp
    private LocalDateTime updatedAt;

    // One instrument can have many trades - lazy loaded for performance
    @OneToMany(mappedBy = "instrument", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private List<Trade> trades;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }
}
