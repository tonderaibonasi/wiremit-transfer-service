package com.wiremit.transfer.dto.request;

import java.math.BigDecimal;

import jakarta.validation.constraints.NotNull;

public record FeeQuoteRequest(@NotNull(message = "Amount is required.") BigDecimal amount) {
}
