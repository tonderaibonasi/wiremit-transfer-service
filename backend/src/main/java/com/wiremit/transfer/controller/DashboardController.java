package com.wiremit.transfer.controller;

import java.util.List;

import com.wiremit.transfer.dto.request.FeeQuoteRequest;
import com.wiremit.transfer.dto.response.FeeQuoteResponse;
import com.wiremit.transfer.dto.response.NamedResourceResponse;
import com.wiremit.transfer.dto.response.ReportResponse;
import com.wiremit.transfer.dto.response.TransferRulesResponse;
import com.wiremit.transfer.service.DashboardService;
import com.wiremit.transfer.service.FeeCalculator;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DashboardController {

    private final DashboardService dashboard;
    private final FeeCalculator fees;

    public DashboardController(DashboardService dashboard, FeeCalculator fees) {
        this.dashboard = dashboard;
        this.fees = fees;
    }

    @GetMapping("/workspace/options")
    public TransferRulesResponse options() {
        return fees.rules();
    }

    @GetMapping("/customers")
    public List<NamedResourceResponse> customers() {
        return dashboard.customers();
    }

    @GetMapping("/customers/{id}/recipients")
    public List<NamedResourceResponse> recipients(@PathVariable Long id) {
        return dashboard.recipients(id);
    }

    @PostMapping("/transfers/quote")
    public FeeQuoteResponse quote(@Valid @RequestBody FeeQuoteRequest request) {
        return fees.quote(request.amount());
    }

    @GetMapping("/reports/{type}")
    public ReportResponse report(@PathVariable String type) {
        return dashboard.report(type);
    }
}
