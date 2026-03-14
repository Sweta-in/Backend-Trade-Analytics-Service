package com.trading.dto;

import com.trading.model.Trade;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * DTO returned from trade endpoints.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TradeResponse {

    private String tradeId;
    private String instrumentId;
    private String instrumentSymbol;
    private BigDecimal price;
    private Integer quantity;
    private Trade.TradeType tradeType;
    private LocalDateTime timestamp;
    private String traderId;
    private Trade.TradeStatus status;
    private LocalDateTime createdAt;

    public static TradeResponse from(Trade trade) {
        return TradeResponse.builder()
                .tradeId(trade.getTradeId())
                .instrumentId(trade.getInstrument().getInstrumentId())
                .instrumentSymbol(trade.getInstrument().getSymbol())
                .price(trade.getPrice())
                .quantity(trade.getQuantity())
                .tradeType(trade.getTradeType())
                .timestamp(trade.getTimestamp())
                .traderId(trade.getTraderId())
                .status(trade.getStatus())
                .createdAt(trade.getCreatedAt())
                .build();
    }
}
