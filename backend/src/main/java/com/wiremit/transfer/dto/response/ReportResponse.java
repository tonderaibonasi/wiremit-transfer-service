package com.wiremit.transfer.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public record ReportResponse(
        String title, String description, List<Column> columns,
        List<Map<String, Object>> rows, Instant generatedAt) {

    public record Column(String key, String label, String type) {
    }
}
