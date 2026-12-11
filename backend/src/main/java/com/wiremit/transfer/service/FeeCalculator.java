package com.wiremit.transfer.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.springframework.stereotype.Component;

@Component
public class FeeCalculator {

    private static final BigDecimal FEE_RATE = new BigDecimal("0.03");
    private static final BigDecimal MINIMUM_FEE = new BigDecimal("2.00");
    private static final BigDecimal MINIMUM_AMOUNT = new BigDecimal("10.00");
    private static final BigDecimal MAXIMUM_AMOUNT = new BigDecimal("1000.00");

    public BigDecimal calculateFee(BigDecimal amount) {
        if (amount == null) {
            throw new IllegalArgumentException("Amount is required.");
        }
        if (amount.compareTo(MINIMUM_AMOUNT) < 0 || amount.compareTo(MAXIMUM_AMOUNT) > 0) {
            throw new IllegalArgumentException("Amount must be between USD 10.00 and USD 1000.00.");
        }
        if (amount.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("Amount must have no more than two decimal places.");
        }

        return amount.multiply(FEE_RATE)
                .max(MINIMUM_FEE)
                .setScale(2, RoundingMode.HALF_UP);
    }
}
