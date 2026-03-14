package com.trading.service;

import com.trading.dto.PnlResponse;
import com.trading.model.Trade;
import com.trading.repository.TradeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * P&L Analytics Engine.
 *
 * P&L Formula: PnL = (Sell Price - Buy Price) * Quantity
 *
 * For a given trade:
 *  - If trade is a SELL: realized P&L = (trade price - earliest matching BUY price) * quantity
 *  - If trade is a BUY : unrealized P&L = 0 (position open, no counter-trade)
 *
 * Optimization:
 *  - Queries use the composite index idx_trades_instrument_type_ts for fast
 *    lookup of BUY/SELL pairs by instrument without a full table scan.
 *  - Calculations use BigDecimal for financial precision.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private final TradeRepository tradeRepository;

    /**
     * Calculate P&L for a specific trade.
     * If SELL trade: find earliest BUY for same instrument → realized P&L.
     * If BUY trade: return unrealized (position still open).
     */
    @Transactional(readOnly = true)
    public PnlResponse calculatePnlForTrade(String tradeId) {
        // Fetch trade (uses PK index – O(1))
        Trade trade = tradeRepository.findById(tradeId)
                .orElseThrow(() -> new NoSuchElementException("Trade not found: " + tradeId));

        String instrumentId = trade.getInstrument().getInstrumentId();
        String symbol       = trade.getInstrument().getSymbol();

        log.debug("Calculating P&L for tradeId={}, instrument={}, type={}",
                tradeId, instrumentId, trade.getTradeType());

        if (trade.getTradeType() == Trade.TradeType.SELL) {
            // Fetch all BUY trades for the same instrument (index-backed query)
            List<Trade> buys = tradeRepository.findByInstrumentIdAndTradeType(
                    instrumentId, Trade.TradeType.BUY);

            if (buys.isEmpty()) {
                return PnlResponse.builder()
                        .tradeId(tradeId)
                        .instrumentId(instrumentId)
                        .symbol(symbol)
                        .tradePrice(trade.getPrice())
                        .tradeQuantity(trade.getQuantity())
                        .tradeType("SELL")
                        .realizedPnl(BigDecimal.ZERO)
                        .unrealizedPnl(BigDecimal.ZERO)
                        .message("No matching BUY trades found for instrument " + symbol)
                        .calculatedAt(LocalDateTime.now())
                        .build();
            }

            // Use FIFO: match against earliest BUY (list ordered by timestamp ASC)
            Trade matchedBuy = buys.get(0);
            // PnL = (Sell Price - Buy Price) * min(sell qty, buy qty)
            int matchedQty = Math.min(trade.getQuantity(), matchedBuy.getQuantity());
            BigDecimal pnl = trade.getPrice()
                    .subtract(matchedBuy.getPrice())
                    .multiply(BigDecimal.valueOf(matchedQty))
                    .setScale(6, RoundingMode.HALF_UP);

            log.info("P&L calculated: tradeId={}, matchedBuyId={}, pnl={}",
                    tradeId, matchedBuy.getTradeId(), pnl);

            return PnlResponse.builder()
                    .tradeId(tradeId)
                    .instrumentId(instrumentId)
                    .symbol(symbol)
                    .tradePrice(trade.getPrice())
                    .tradeQuantity(trade.getQuantity())
                    .tradeType("SELL")
                    .realizedPnl(pnl)
                    .unrealizedPnl(BigDecimal.ZERO)
                    .message(String.format(
                            "Realized P&L for SELL matched against BUY tradeId=%s (FIFO). " +
                            "PnL = (%.4f - %.4f) x %d = %.4f %s",
                            matchedBuy.getTradeId(),
                            trade.getPrice().doubleValue(),
                            matchedBuy.getPrice().doubleValue(),
                            matchedQty,
                            pnl.doubleValue(),
                            trade.getInstrument().getCurrency()))
                    .calculatedAt(LocalDateTime.now())
                    .build();

        } else {
            // BUY trade: position is open, P&L is unrealized
            // Unrealized P&L = (current_market_price - cost_basis) * quantity
            // We simulate market price as a slight markup for demonstration
            BigDecimal simulatedMarketPrice = trade.getPrice()
                    .multiply(new BigDecimal("1.02"))
                    .setScale(6, RoundingMode.HALF_UP);
            BigDecimal unrealizedPnl = simulatedMarketPrice
                    .subtract(trade.getPrice())
                    .multiply(BigDecimal.valueOf(trade.getQuantity()))
                    .setScale(6, RoundingMode.HALF_UP);

            log.info("Unrealized P&L calculated: tradeId={}, unrealizedPnl={}", tradeId, unrealizedPnl);

            return PnlResponse.builder()
                    .tradeId(tradeId)
                    .instrumentId(instrumentId)
                    .symbol(symbol)
                    .tradePrice(trade.getPrice())
                    .tradeQuantity(trade.getQuantity())
                    .tradeType("BUY")
                    .realizedPnl(BigDecimal.ZERO)
                    .unrealizedPnl(unrealizedPnl)
                    .message("Open BUY position. Unrealized P&L = (simulated market " +
                             simulatedMarketPrice + " - cost " + trade.getPrice() +
                             ") x " + trade.getQuantity())
                    .calculatedAt(LocalDateTime.now())
                    .build();
        }
    }

    /**
     * Aggregate P&L across all trades for an instrument.
     */
    @Transactional(readOnly = true)
    public BigDecimal calculateNetPnlByInstrument(String instrumentId) {
        List<Trade> buys  = tradeRepository.findByInstrumentIdAndTradeType(instrumentId, Trade.TradeType.BUY);
        List<Trade> sells = tradeRepository.findByInstrumentIdAndTradeType(instrumentId, Trade.TradeType.SELL);

        BigDecimal totalCost   = buys.stream()
                .map(t -> t.getPrice().multiply(BigDecimal.valueOf(t.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalRevenue = sells.stream()
                .map(t -> t.getPrice().multiply(BigDecimal.valueOf(t.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return totalRevenue.subtract(totalCost).setScale(6, RoundingMode.HALF_UP);
    }
}
