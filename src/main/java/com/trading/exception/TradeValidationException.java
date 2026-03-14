package com.trading.exception;

import lombok.Getter;

import java.util.List;

/**
 * Thrown when trade data fails business-rule validation.
 */
@Getter
public class TradeValidationException extends RuntimeException {

    private final List<String> errors;

    public TradeValidationException(String message, List<String> errors) {
        super(message);
        this.errors = errors;
    }

    public TradeValidationException(String message) {
        super(message);
        this.errors = List.of(message);
    }
}
