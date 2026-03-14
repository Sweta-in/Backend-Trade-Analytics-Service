package com.trading.util;

import com.trading.dto.TradeRequest;
import com.trading.model.Instrument;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Centralized trade data validation utility.
 * Performs business-rule validation beyond what Bean Validation handles.
 *
 * Optimization: validations are short-circuit; fail-fast approach.
 */
@Slf4j
@Component
public class ValidationUtils {

    private static final BigDecimal MAX_TRADE_PRICE    = new BigDecimal("9_999_999");
    private static final int        MAX_TRADE_QUANTITY  = 10_000_000;
    private static final int        MAX_FUTURE_MINUTES  = 5; // allow 5-min clock skew

    /**
     * Validate a trade request against business rules.
     * @return list of validation error messages (empty = valid)
     */
    public List<String> validateTradeRequest(TradeRequest request, Instrument instrument) {
        List<String> errors = new ArrayList<>();

        if (request == null) {
            errors.add("Trade request cannot be null");
            return errors;
        }

        // Price bounds check
        if (request.getPrice() != null) {
            if (request.getPrice().compareTo(MAX_TRADE_PRICE) > 0) {
                errors.add(String.format("Price %.2f exceeds maximum allowed %s",
                        request.getPrice(), MAX_TRADE_PRICE));
            }
        }

        // Quantity bounds check
        if (request.getQuantity() != null && request.getQuantity() > MAX_TRADE_QUANTITY) {
            errors.add(String.format("Quantity %d exceeds maximum allowed %d",
                    request.getQuantity(), MAX_TRADE_QUANTITY));
        }

        // Timestamp must not be in the future (with small clock-skew allowance)
        if (request.getTimestamp() != null) {
            LocalDateTime maxAllowed = LocalDateTime.now().plusMinutes(MAX_FUTURE_MINUTES);
            if (request.getTimestamp().isAfter(maxAllowed)) {
                errors.add("Trade timestamp cannot be significantly in the future: " + request.getTimestamp());
            }
        }

        // Instrument must exist in reference data
        if (instrument == null) {
            errors.add("Unknown instrument ID: " + request.getInstrumentId()
                    + ". Instrument must exist in reference data before trading.");
        }

        if (!errors.isEmpty()) {
            log.warn("Trade validation failed for instrument={}, errors={}",
                    request.getInstrumentId(), errors);
        }

        return errors;
    }

    /**
     * Validate an instrument before storing it.
     */
    public List<String> validateInstrument(Instrument instrument) {
        List<String> errors = new ArrayList<>();

        if (instrument == null) {
            errors.add("Instrument cannot be null");
            return errors;
        }

        // Currency must be 3- or 4-character ISO code
        if (instrument.getCurrency() != null) {
            int len = instrument.getCurrency().trim().length();
            if (len < 3 || len > 4) {
                errors.add("Currency must be a valid ISO code (3-4 chars): " + instrument.getCurrency());
            }
        }

        return errors;
    }
}
