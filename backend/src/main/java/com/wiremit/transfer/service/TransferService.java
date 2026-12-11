package com.wiremit.transfer.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import com.wiremit.transfer.dto.request.CreateTransferRequest;
import com.wiremit.transfer.dto.response.TransferResponse;
import com.wiremit.transfer.entity.Transfer;
import com.wiremit.transfer.entity.TransferStatus;
import com.wiremit.transfer.exception.ResourceNotFoundException;
import com.wiremit.transfer.exception.TransferConflictException;
import com.wiremit.transfer.repository.CustomerRepository;
import com.wiremit.transfer.repository.RecipientRepository;
import com.wiremit.transfer.repository.TransferRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class TransferService {

    private final CustomerRepository customers;
    private final RecipientRepository recipients;
    private final TransferRepository transfers;
    private final FeeCalculator feeCalculator;

    public TransferService(CustomerRepository customers, RecipientRepository recipients,
            TransferRepository transfers, FeeCalculator feeCalculator) {
        this.customers = customers;
        this.recipients = recipients;
        this.transfers = transfers;
        this.feeCalculator = feeCalculator;
    }

    @Transactional
    public TransferResponse create(CreateTransferRequest request) {
        BigDecimal fee = feeCalculator.calculateFee(request.amount());
        if (!customers.existsById(request.customerId())) {
            throw new IllegalArgumentException("Customer does not exist.");
        }
        if (!recipients.existsByIdAndCustomerId(request.recipientId(), request.customerId())) {
            throw new IllegalArgumentException("Recipient does not exist or does not belong to this customer.");
        }
        BigDecimal amount = request.amount().setScale(2, RoundingMode.UNNECESSARY);
        Transfer transfer = new Transfer(request.customerId(), request.recipientId(), amount, fee);
        return TransferResponse.from(transfers.saveAndFlush(transfer));
    }

    public TransferResponse get(Long id) {
        requirePositiveId(id);
        return TransferResponse.from(transfers.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Transfer not found.")));
    }

    @Transactional
    public TransferResponse cancel(Long id) {
        requirePositiveId(id);
        Transfer transfer = transfers.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Transfer not found."));
        if (transfer.getStatus() != TransferStatus.PENDING) {
            throw new TransferConflictException("Only PENDING transfers can be cancelled.");
        }
        transfer.cancel();
        return TransferResponse.from(transfer);
    }

    public List<TransferResponse> list(Long customerId, TransferStatus status) {
        requirePositiveId(customerId);
        if (!customers.existsById(customerId)) {
            throw new ResourceNotFoundException("Customer not found.");
        }
        List<Transfer> results = status == null
                ? transfers.findByCustomerIdOrderByCreatedAtDescIdDesc(customerId)
                : transfers.findByCustomerIdAndStatusOrderByCreatedAtDescIdDesc(customerId, status);
        return results.stream().map(TransferResponse::from).toList();
    }

    private void requirePositiveId(Long id) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("ID must be positive.");
        }
    }
}
