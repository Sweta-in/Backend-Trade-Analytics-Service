package com.trading.service;

import com.trading.dto.TradeRequest;
import com.trading.dto.TradeResponse;
import com.trading.exception.TradeValidationException;
import com.trading.model.Instrument;
import com.trading.model.Trade;
import com.trading.repository.InstrumentRepository;
import com.trading.repository.TradeRepository;
import com.trading.util.ValidationUtils;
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
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for TradeService.
 * Uses Mockito to isolate the service from database dependencies.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("TradeService Unit Tests")
class TradeServiceTest {

    @Mock
    private TradeRepository tradeRepository;

    @Mock
    private InstrumentRepository instrumentRepository;

    @Mock
    private ValidationUtils validationUtils;

    @InjectMocks
    private TradeService tradeService;

    private Instrument testInstrument;
    private TradeRequest validRequest;

    @BeforeEach
    void setUp() {
        testInstrument = Instrument.builder()
                .instrumentId("INS001")
                .symbol("AAPL")
                .exchange("NASDAQ")
                .sector("Technology")
                .currency("USD")
                .build();

        validRequest = TradeRequest.builder()
                .instrumentId("INS001")
                .price(new BigDecimal("150.25"))
                .quantity(100)
                .tradeType(Trade.TradeType.BUY)
                .timestamp(LocalDateTime.now().minusHours(1))
                .traderId("TRADER_ALPHA")
                .build();
    }

    @Test
    @DisplayName("Should successfully ingest a valid BUY trade")
    void shouldIngestValidBuyTrade() {
        // Arrange
        when(instrumentRepository.findById("INS001")).thenReturn(Optional.of(testInstrument));
        when(validationUtils.validateTradeRequest(any(), any())).thenReturn(List.of());
        when(tradeRepository.save(any(Trade.class))).thenAnswer(inv -> {
            Trade t = inv.getArgument(0);
            // Simulate @PrePersist
            t.setCreatedAt(LocalDateTime.now());
            t.setStatus(Trade.TradeStatus.ACCEPTED);
            return t;
        });

        // Act
        TradeResponse response = tradeService.ingestTrade(validRequest);

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.getInstrumentId()).isEqualTo("INS001");
        assertThat(response.getPrice()).isEqualByComparingTo("150.25");
        assertThat(response.getQuantity()).isEqualTo(100);
        assertThat(response.getTradeType()).isEqualTo(Trade.TradeType.BUY);
        assertThat(response.getStatus()).isEqualTo(Trade.TradeStatus.ACCEPTED);
        assertThat(response.getTradeId()).isNotNull(); // UUID assigned

        verify(tradeRepository, times(1)).save(any(Trade.class));
        verify(instrumentRepository, times(1)).findById("INS001");
    }

    @Test
    @DisplayName("Should reject trade when instrument does not exist")
    void shouldRejectTradeWhenInstrumentMissing() {
        // Arrange
        when(instrumentRepository.findById("INVALID")).thenReturn(Optional.empty());
        when(validationUtils.validateTradeRequest(any(), isNull()))
                .thenReturn(List.of("Unknown instrument ID: INVALID"));

        validRequest.setInstrumentId("INVALID");

        // Act & Assert
        assertThatThrownBy(() -> tradeService.ingestTrade(validRequest))
                .isInstanceOf(TradeValidationException.class)
                .hasMessageContaining("validation failed");

        verify(tradeRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should reject trade when validation errors are present")
    void shouldRejectTradeOnValidationErrors() {
        // Arrange
        when(instrumentRepository.findById("INS001")).thenReturn(Optional.of(testInstrument));
        when(validationUtils.validateTradeRequest(any(), any()))
                .thenReturn(List.of("Price exceeds maximum allowed", "Timestamp is in the future"));

        // Act & Assert
        assertThatThrownBy(() -> tradeService.ingestTrade(validRequest))
                .isInstanceOf(TradeValidationException.class);

        verify(tradeRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should successfully ingest a valid SELL trade")
    void shouldIngestValidSellTrade() {
        // Arrange
        validRequest.setTradeType(Trade.TradeType.SELL);
        when(instrumentRepository.findById("INS001")).thenReturn(Optional.of(testInstrument));
        when(validationUtils.validateTradeRequest(any(), any())).thenReturn(List.of());
        when(tradeRepository.save(any(Trade.class))).thenAnswer(inv -> {
            Trade t = inv.getArgument(0);
            t.setCreatedAt(LocalDateTime.now());
            t.setStatus(Trade.TradeStatus.ACCEPTED);
            return t;
        });

        // Act
        TradeResponse response = tradeService.ingestTrade(validRequest);

        // Assert
        assertThat(response.getTradeType()).isEqualTo(Trade.TradeType.SELL);
        assertThat(response.getStatus()).isEqualTo(Trade.TradeStatus.ACCEPTED);
    }

    @Test
    @DisplayName("Batch ingestion should skip invalid trades and persist valid ones")
    void shouldSkipInvalidTradesInBatch() {
        // Arrange
        TradeRequest invalidRequest = TradeRequest.builder()
                .instrumentId("UNKNOWN")
                .price(new BigDecimal("100"))
                .quantity(50)
                .tradeType(Trade.TradeType.BUY)
                .timestamp(LocalDateTime.now().minusMinutes(10))
                .traderId("T1")
                .build();

        when(instrumentRepository.findById("INS001")).thenReturn(Optional.of(testInstrument));
        when(instrumentRepository.findById("UNKNOWN")).thenReturn(Optional.empty());
        when(validationUtils.validateTradeRequest(eq(validRequest), any())).thenReturn(List.of());
        when(validationUtils.validateTradeRequest(eq(invalidRequest), isNull()))
                .thenReturn(List.of("Unknown instrument: UNKNOWN"));

        when(tradeRepository.saveAll(anyList())).thenAnswer(inv -> {
            List<Trade> trades = inv.getArgument(0);
            trades.forEach(t -> {
                t.setCreatedAt(LocalDateTime.now());
                t.setStatus(Trade.TradeStatus.ACCEPTED);
            });
            return trades;
        });

        // Act
        List<TradeResponse> responses = tradeService.ingestBatch(List.of(validRequest, invalidRequest));

        // Assert
        assertThat(responses).hasSize(1); // Only 1 valid trade saved
        verify(tradeRepository, times(1)).saveAll(anyList());
    }

    @Test
    @DisplayName("Count trades should delegate to repository")
    void shouldCountAllTrades() {
        when(tradeRepository.count()).thenReturn(42L);
        assertThat(tradeService.countTrades()).isEqualTo(42L);
    }
}
