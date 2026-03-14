package com.trading.service;

import com.trading.dto.PnlResponse;
import com.trading.model.Instrument;
import com.trading.model.Trade;
import com.trading.repository.TradeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for AnalyticsService P&L calculations.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("AnalyticsService Unit Tests")
class AnalyticsServiceTest {

    @Mock
    private TradeRepository tradeRepository;

    @InjectMocks
    private AnalyticsService analyticsService;

    private Instrument instrument;

    @BeforeEach
    void setUp() {
        instrument = Instrument.builder()
                .instrumentId("INS001")
                .symbol("AAPL")
                .exchange("NASDAQ")
                .sector("Technology")
                .currency("USD")
                .build();
    }

    @Test
    @DisplayName("SELL trade with matching BUY should produce positive realized P&L")
    void shouldCalculatePositivePnLForSellWithMatchingBuy() {
        // Arrange: BUY at $100, SELL at $150 → P&L = (150-100)*100 = $5000
        Trade buyTrade = buildTrade("buy-1", Trade.TradeType.BUY, "100.0000", 100);
        Trade sellTrade = buildTrade("sell-1", Trade.TradeType.SELL, "150.0000", 100);

        when(tradeRepository.findById("sell-1")).thenReturn(Optional.of(sellTrade));
        when(tradeRepository.findByInstrumentIdAndTradeType("INS001", Trade.TradeType.BUY))
                .thenReturn(List.of(buyTrade));

        // Act
        PnlResponse response = analyticsService.calculatePnlForTrade("sell-1");

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.getRealizedPnl()).isGreaterThan(BigDecimal.ZERO);
        assertThat(response.getRealizedPnl())
                .isEqualByComparingTo(new BigDecimal("5000.000000"));
        assertThat(response.getTradeType()).isEqualTo("SELL");
        assertThat(response.getMessage()).contains("Realized P&L");
    }

    @Test
    @DisplayName("SELL trade with no matching BUY should return zero P&L")
    void shouldReturnZeroPnLWhenNoBuyExists() {
        // Arrange
        Trade sellTrade = buildTrade("sell-2", Trade.TradeType.SELL, "150.0000", 100);

        when(tradeRepository.findById("sell-2")).thenReturn(Optional.of(sellTrade));
        when(tradeRepository.findByInstrumentIdAndTradeType("INS001", Trade.TradeType.BUY))
                .thenReturn(List.of());

        // Act
        PnlResponse response = analyticsService.calculatePnlForTrade("sell-2");

        // Assert
        assertThat(response.getRealizedPnl()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(response.getMessage()).contains("No matching BUY");
    }

    @Test
    @DisplayName("BUY trade should return unrealized P&L, not realized")
    void shouldReturnUnrealizedPnLForBuyTrade() {
        // Arrange
        Trade buyTrade = buildTrade("buy-2", Trade.TradeType.BUY, "200.0000", 50);
        when(tradeRepository.findById("buy-2")).thenReturn(Optional.of(buyTrade));

        // Act
        PnlResponse response = analyticsService.calculatePnlForTrade("buy-2");

        // Assert
        assertThat(response.getRealizedPnl()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(response.getUnrealizedPnl()).isGreaterThan(BigDecimal.ZERO);
        assertThat(response.getTradeType()).isEqualTo("BUY");
        assertThat(response.getMessage()).contains("unrealized");
    }

    @Test
    @DisplayName("Should throw NoSuchElementException for unknown trade ID")
    void shouldThrowWhenTradeNotFound() {
        when(tradeRepository.findById("unknown")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> analyticsService.calculatePnlForTrade("unknown"))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("Trade not found");
    }

    @Test
    @DisplayName("SELL trade at a loss should produce negative P&L")
    void shouldCalculateNegativePnlForSellAtLoss() {
        // Arrange: BUY at $200, SELL at $180 → P&L = (180-200)*100 = -$2000
        Trade buyTrade  = buildTrade("buy-3", Trade.TradeType.BUY,  "200.0000", 100);
        Trade sellTrade = buildTrade("sell-3", Trade.TradeType.SELL, "180.0000", 100);

        when(tradeRepository.findById("sell-3")).thenReturn(Optional.of(sellTrade));
        when(tradeRepository.findByInstrumentIdAndTradeType("INS001", Trade.TradeType.BUY))
                .thenReturn(List.of(buyTrade));

        // Act
        PnlResponse response = analyticsService.calculatePnlForTrade("sell-3");

        // Assert
        assertThat(response.getRealizedPnl()).isLessThan(BigDecimal.ZERO);
        assertThat(response.getRealizedPnl())
                .isEqualByComparingTo(new BigDecimal("-2000.000000"));
    }

    private Trade buildTrade(String id, Trade.TradeType type, String price, int qty) {
        return Trade.builder()
                .tradeId(id)
                .instrument(instrument)
                .price(new BigDecimal(price))
                .quantity(qty)
                .tradeType(type)
                .timestamp(LocalDateTime.now().minusHours(1))
                .traderId("TRADER_ALPHA")
                .status(Trade.TradeStatus.ACCEPTED)
                .build();
    }
}
