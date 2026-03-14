package com.trading.dto;

import com.trading.model.Trade;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * DTO for incoming trade ingestion requests.
 * Decoupled from the entity to allow independent validation.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TradeRequest {

    @NotBlank(message = "Instrument ID is required")
    private String instrumentId;

    @NotNull(message = "Price is required")
    @DecimalMin(value = "0.000001", message = "Price must be positive")
    private BigDecimal price;

    @NotNull(message = "Quantity is required")
    @Min(value = 1, message = "Quantity must be at least 1")
    private Integer quantity;

    @NotNull(message = "Trade type is required")
    private Trade.TradeType tradeType;

    @NotNull(message = "Timestamp is required")
    private LocalDateTime timestamp;

    @NotBlank(message = "Trader ID is required")
    @Size(max = 50, message = "Trader ID must not exceed 50 characters")
    private String traderId;
}
