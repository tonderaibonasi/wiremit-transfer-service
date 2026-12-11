package com.wiremit.transfer.dto.response;

import java.math.BigDecimal;
import java.util.List;

import com.wiremit.transfer.entity.TransferStatus;

public record TransferRulesResponse(
        String currency, BigDecimal minimumAmount, BigDecimal maximumAmount,
        BigDecimal amountStep, String feeDescription, TransferStatus initialStatus,
        List<TransferStatus> statuses) {
}
