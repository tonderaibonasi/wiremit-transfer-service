package com.wiremit.transfer.dto.response;

import java.math.BigDecimal;

public record FeeQuoteResponse(BigDecimal amount, BigDecimal fee, BigDecimal total) {
}
