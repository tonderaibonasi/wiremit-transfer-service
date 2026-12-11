package com.wiremit.transfer.service;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FeeCalculatorTest {

    private final FeeCalculator calculator = new FeeCalculator();

    @ParameterizedTest
    @CsvSource({
        "10.00, 2.00",
        "50.00, 2.00",
        "66.67, 2.00",
        "100.00, 3.00",
        "1000.00, 30.00"
    })
    void calculatesRequiredFees(String amount, String expectedFee) {
        BigDecimal actualFee = calculator.calculateFee(new BigDecimal(amount));
        System.out.printf("Amount: USD %s | Expected fee: USD %s | Actual fee: USD %s%n",
                amount, expectedFee, actualFee.toPlainString());
        assertEquals(new BigDecimal(expectedFee), actualFee);
    }

    @ParameterizedTest
    @CsvSource({
        "66.66, 2.00",
        "66.83, 2.00",
        "66.84, 2.01",
        "100.49, 3.01",
        "100.50, 3.02",
        "10, 2.00",
        "100.000, 3.00"
    })
    void appliesMinimumAndRoundsToCents(String amount, String expectedFee) {
        assertEquals(new BigDecimal(expectedFee), calculator.calculateFee(new BigDecimal(amount)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"-10.00", "0", "9.99", "1000.01", "100.001"})
    void rejectsInvalidAmounts(String amount) {
        assertThrows(IllegalArgumentException.class,
                () -> calculator.calculateFee(new BigDecimal(amount)));
    }

    @Test
    void rejectsMissingAmount() {
        assertThrows(IllegalArgumentException.class, () -> calculator.calculateFee(null));
    }
}
