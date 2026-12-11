package com.wiremit.transfer.repository;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.wiremit.transfer.dto.response.NamedResourceResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class DashboardRepository {

    private final JdbcTemplate jdbc;

    public DashboardRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<NamedResourceResponse> customers() {
        return jdbc.query("SELECT id, name FROM customers ORDER BY id",
                (row, index) -> new NamedResourceResponse(row.getLong("id"), row.getString("name")));
    }

    public List<NamedResourceResponse> recipients(Long customerId) {
        return jdbc.query("SELECT id, name FROM recipients WHERE customer_id = ? ORDER BY id",
                (row, index) -> new NamedResourceResponse(row.getLong("id"), row.getString("name")),
                customerId);
    }

    public List<Map<String, Object>> pendingTransfers(OffsetDateTime cutoff) {
        return jdbc.query("""
                SELECT t.id, c.name AS customer_name, r.name AS recipient_name,
                       t.amount, t.fee, t.total, t.status, t.created_at
                FROM transfers t
                JOIN customers c ON c.id = t.customer_id
                JOIN recipients r ON r.id = t.recipient_id
                WHERE t.status = 'PENDING' AND t.created_at < ?
                ORDER BY t.created_at, t.id
                """, (row, index) -> {
                    Map<String, Object> result = new LinkedHashMap<>();
                    result.put("id", row.getLong("id"));
                    result.put("customerName", row.getString("customer_name"));
                    result.put("recipientName", row.getString("recipient_name"));
                    result.put("amount", row.getBigDecimal("amount"));
                    result.put("fee", row.getBigDecimal("fee"));
                    result.put("total", row.getBigDecimal("total"));
                    result.put("status", row.getString("status"));
                    result.put("createdAt", row.getObject("created_at", OffsetDateTime.class).toInstant());
                    return result;
                }, cutoff);
    }

    public List<Map<String, Object>> monthlyTotals(OffsetDateTime start, OffsetDateTime end) {
        return jdbc.query("""
                SELECT c.id, c.name, COALESCE(SUM(t.amount), 0.00) AS total_amount,
                       COALESCE(SUM(t.fee), 0.00) AS total_fees
                FROM customers c
                LEFT JOIN transfers t ON t.customer_id = c.id
                    AND t.created_at >= ? AND t.created_at < ?
                GROUP BY c.id, c.name
                ORDER BY total_amount DESC, total_fees DESC, c.id
                """, (row, index) -> {
                    Map<String, Object> result = new LinkedHashMap<>();
                    result.put("customerName", row.getString("name"));
                    result.put("amount", row.getBigDecimal("total_amount"));
                    result.put("fee", row.getBigDecimal("total_fees"));
                    return result;
                }, start, end);
    }

    public List<Map<String, Object>> customersWithoutTransfers() {
        return jdbc.query("""
                SELECT c.id, c.name FROM customers c
                WHERE NOT EXISTS (SELECT 1 FROM transfers t WHERE t.customer_id = c.id)
                ORDER BY c.id
                """, (row, index) -> Map.<String, Object>of(
                        "id", row.getLong("id"), "customerName", row.getString("name")));
    }
}
