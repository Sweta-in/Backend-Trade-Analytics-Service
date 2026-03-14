package com.trading.dto;

import com.trading.model.Trade;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Lightweight event payload broadcast over WebSocket to all subscribers of /topic/trades.
 *
 * Deliberately a slimmer projection than TradeResponse:
 *  - avoids exposing internal entity graph over the wire
 *  - makes the client contract explicit and stable
 *
 * Serialised to JSON by Jackson automatically via SimpMessagingTemplate.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TradeEvent {

    /** Unique trade identifier (UUID string). */
    private String tradeId;

    /** Execution price of the trade. */
    private BigDecimal price;

    /** Number of units traded. */
    private int quantity;

    /** BUY or SELL. */
    private Trade.TradeType tradeType;

    /** Instrument identifier (ticker / ISIN). */
    private String instrumentId;

    /** Ticker symbol of the instrument (e.g. AAPL, TSLA). */
    private String instrumentSymbol;

    /** Trader who submitted the trade. */
    private String traderId;

    /** Server-side timestamp of trade ingestion. */
    private LocalDateTime timestamp;

    /** Event type label – always "TRADE_CREATED" for new-trade events. */
    private String eventType;

    // ------------------------------------------------------------------ //
    // Factory helpers                                                      //
    // ------------------------------------------------------------------ //

    /**
     * Build a TradeEvent from a persisted Trade entity.
     * Called in TradeService immediately after the trade is saved.
     */
    public static TradeEvent fromTrade(Trade trade) {
        return TradeEvent.builder()
                .tradeId(trade.getTradeId())
                .price(trade.getPrice())
                .quantity(trade.getQuantity())
                .tradeType(trade.getTradeType())
                .instrumentId(trade.getInstrument().getInstrumentId())
                .instrumentSymbol(trade.getInstrument().getSymbol())   // Instrument.symbol field
                .traderId(trade.getTraderId())
                .timestamp(trade.getTimestamp())
                .eventType("TRADE_CREATED")
                .build();
    }
}
