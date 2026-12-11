package com.wiremit.transfer.dto.request;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CreateTransferRequest(
        @NotNull(message = "Customer ID is required.")
        @Positive(message = "Customer ID must be positive.") Long customerId,
        @NotNull(message = "Recipient ID is required.")
        @Positive(message = "Recipient ID must be positive.") Long recipientId,
        @NotNull(message = "Amount is required.")
        @DecimalMin(value = "10.00", message = "Amount must be at least USD 10.00.")
        @DecimalMax(value = "1000.00", message = "Amount must not exceed USD 1000.00.")
        BigDecimal amount) {
}
