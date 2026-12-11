package com.wiremit.transfer.dto.response;

import java.math.BigDecimal;
import java.time.Instant;

import com.wiremit.transfer.entity.Transfer;
import com.wiremit.transfer.entity.TransferStatus;

public record TransferResponse(
        Long id, Long customerId, Long recipientId, BigDecimal amount,
        BigDecimal fee, BigDecimal total, TransferStatus status, Instant createdAt,
        boolean cancellable) {

    public static TransferResponse from(Transfer transfer) {
        return new TransferResponse(transfer.getId(), transfer.getCustomerId(),
                transfer.getRecipientId(), transfer.getAmount(), transfer.getFee(),
                transfer.getTotal(), transfer.getStatus(), transfer.getCreatedAt(),
                transfer.getStatus() == TransferStatus.PENDING);
    }
}
