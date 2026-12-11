package com.wiremit.transfer.controller;

import java.net.URI;
import java.util.List;

import com.wiremit.transfer.dto.request.CreateTransferRequest;
import com.wiremit.transfer.dto.response.TransferResponse;
import com.wiremit.transfer.entity.TransferStatus;
import com.wiremit.transfer.service.TransferService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TransferController {

    private final TransferService service;

    public TransferController(TransferService service) {
        this.service = service;
    }

    @PostMapping("/transfers")
    public ResponseEntity<TransferResponse> create(@Valid @RequestBody CreateTransferRequest request) {
        TransferResponse transfer = service.create(request);
        return ResponseEntity.created(URI.create("/transfers/" + transfer.id())).body(transfer);
    }

    @GetMapping("/transfers/{id}")
    public TransferResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @PatchMapping("/transfers/{id}/cancel")
    public TransferResponse cancel(@PathVariable Long id) {
        return service.cancel(id);
    }

    @GetMapping("/customers/{id}/transfers")
    public List<TransferResponse> list(@PathVariable Long id,
            @RequestParam(required = false) TransferStatus status) {
        return service.list(id, status);
    }
}
