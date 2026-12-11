package com.wiremit.transfer.service;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;

import com.wiremit.transfer.dto.response.NamedResourceResponse;
import com.wiremit.transfer.dto.response.ReportResponse;
import com.wiremit.transfer.dto.response.ReportResponse.Column;
import com.wiremit.transfer.exception.ResourceNotFoundException;
import com.wiremit.transfer.repository.CustomerRepository;
import com.wiremit.transfer.repository.DashboardRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class DashboardService {

    private final DashboardRepository dashboard;
    private final CustomerRepository customers;

    public DashboardService(DashboardRepository dashboard, CustomerRepository customers) {
        this.dashboard = dashboard;
        this.customers = customers;
    }

    public List<NamedResourceResponse> customers() {
        return dashboard.customers();
    }

    public List<NamedResourceResponse> recipients(Long customerId) {
        if (customerId <= 0) {
            throw new IllegalArgumentException("Customer ID must be positive.");
        }
        if (!customers.existsById(customerId)) {
            throw new ResourceNotFoundException("Customer not found.");
        }
        return dashboard.recipients(customerId);
    }

    public ReportResponse report(String type) {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        return switch (type) {
            case "pending" -> new ReportResponse("Pending over one hour",
                    "Pending transfers older than one hour, oldest first. Times shown in UTC.",
                    List.of(new Column("id", "Transfer", "transfer"),
                            new Column("customerName", "Customer", "text"),
                            new Column("recipientName", "Recipient", "text"),
                            new Column("amount", "Amount", "money"),
                            new Column("fee", "Fee", "money"),
                            new Column("total", "Total", "money"),
                            new Column("createdAt", "Created (UTC)", "datetime")),
                    dashboard.pendingTransfers(now.minusHours(1)), now.toInstant());
            case "monthly" -> {
                OffsetDateTime start = now.withDayOfMonth(1).truncatedTo(ChronoUnit.DAYS);
                yield new ReportResponse("Monthly totals · "
                        + now.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)),
                        "UTC calendar month · all statuses · highest total amount first.",
                        List.of(new Column("customerName", "Customer", "text"),
                                new Column("amount", "Total amount", "money"),
                                new Column("fee", "Total fees", "money")),
                        dashboard.monthlyTotals(start, start.plusMonths(1)), now.toInstant());
            }
            case "inactive" -> new ReportResponse("Customers without transfers",
                    "Customers with no transfer records in any status.",
                    List.of(new Column("id", "Customer ID", "text"),
                            new Column("customerName", "Customer", "text")),
                    dashboard.customersWithoutTransfers(), now.toInstant());
            default -> throw new ResourceNotFoundException("Report not found.");
        };
    }
}
