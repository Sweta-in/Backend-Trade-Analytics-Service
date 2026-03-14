package com.trading.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * DTO for P&L analytics response.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PnlResponse {

    private String tradeId;
    private String instrumentId;
    private String symbol;

    private BigDecimal tradePrice;
    private Integer tradeQuantity;
    private String tradeType;

    /** Realized P&L if a matching counter-trade exists */
    private BigDecimal realizedPnl;

    /** Unrealized P&L based on market reference price */
    private BigDecimal unrealizedPnl;

    private String message;
    private LocalDateTime calculatedAt;
}
