package com.wiremit.transfer.controller;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
    "spring.datasource.url=${TEST_DB_URL:jdbc:h2:mem:transfer_api;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE DOMAIN IF NOT EXISTS TIMESTAMPTZ AS TIMESTAMP WITH TIME ZONE}",
    "spring.datasource.username=${TEST_DB_USERNAME:sa}",
    "spring.datasource.password=${TEST_DB_PASSWORD:}",
    "spring.sql.init.mode=always",
    "spring.sql.init.schema-locations=file:../database/schema.sql",
    "spring.sql.init.data-locations=file:../database/sample_data.sql"
})
@AutoConfigureMockMvc
@Transactional
class TransferApiTest {

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry properties) throws IOException {
        String databaseUrl = System.getenv("TEST_DB_URL");
        if (databaseUrl == null || databaseUrl.startsWith("jdbc:h2:")) {
            // H2 supports the constraints but not PostgreSQL's partial-index predicate.
            String schema = Files.readString(Path.of("../database/schema.sql"))
                    .replace("WHERE status = 'PENDING'", "");
            Path schemaFile = Files.createTempFile("transfer-test-schema-", ".sql");
            Files.writeString(schemaFile, schema);
            schemaFile.toFile().deleteOnExit();
            properties.add("spring.sql.init.schema-locations", () -> schemaFile.toUri().toString());
            String sampleData = Files.readString(Path.of("../database/sample_data.sql"))
                    .replace("SET LOCAL TIME ZONE", "SET TIME ZONE")
                    .replaceAll("INTERVAL '(\\d+) hours?'", "INTERVAL '$1' HOUR")
                    .replaceAll("INTERVAL '(\\d+) minutes?'", "INTERVAL '$1' MINUTE")
                    .replaceAll("INTERVAL '(\\d+) days?'", "INTERVAL '$1' DAY");
            Path dataFile = Files.createTempFile("transfer-test-data-", ".sql");
            Files.writeString(dataFile, sampleData);
            dataFile.toFile().deleteOnExit();
            properties.add("spring.sql.init.data-locations", () -> dataFile.toUri().toString());
        }
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private EntityManager entityManager;

    @Test
    void reportsHealthyDatabase() throws Exception {
        mvc.perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));
    }

    @ParameterizedTest
    @CsvSource({"10.00,2.00,12.00", "50.00,2.00,52.00", "66.67,2.00,68.67",
        "100.00,3.00,103.00", "1000.00,30.00,1030.00"})
    void createsAndRetrievesTransfer(String amount, double fee, double total) throws Exception {
        long before = transferCount();
        String location = mvc.perform(post("/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerId\":1,\"recipientId\":1,\"amount\":" + amount + "}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/transfers/")))
                .andExpect(jsonPath("$.customerId").value(1))
                .andExpect(jsonPath("$.recipientId").value(1))
                .andExpect(jsonPath("$.amount").value(Double.parseDouble(amount)))
                .andExpect(jsonPath("$.fee").value(fee))
                .andExpect(jsonPath("$.total").value(total))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andReturn().getResponse().getHeader("Location");

        mvc.perform(get(location))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fee").value(fee))
                .andExpect(jsonPath("$.total").value(total))
                .andExpect(jsonPath("$.status").value("PENDING"));
        assertEquals(before + 1, transferCount());
    }

    @ParameterizedTest
    @ValueSource(strings = {"9.99", "1000.01", "-10", "0", "100.001", "null"})
    void rejectsInvalidAmountWithoutSaving(String amount) throws Exception {
        long before = transferCount();
        mvc.perform(post("/transfers").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerId\":1,\"recipientId\":1,\"amount\":" + amount + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Amount")));
        assertEquals(before, transferCount());
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{}",
        "{\"customerId\":null,\"recipientId\":1,\"amount\":100}",
        "{\"customerId\":1,\"recipientId\":null,\"amount\":100}",
        "{\"customerId\":0,\"recipientId\":1,\"amount\":100}",
        "{\"customerId\":1,\"recipientId\":-1,\"amount\":100}",
        "{\"customerId\":1.5,\"recipientId\":1,\"amount\":100}",
        "{\"customerId\":1,\"recipientId\":1.5,\"amount\":100}",
        "{\"customerId\":\"abc\",\"recipientId\":1,\"amount\":100}",
        "{\"customerId\":1,\"recipientId\":1,\"amount\":\"abc\"}",
        "{broken"
    })
    void rejectsInvalidRequestBody(String body) throws Exception {
        long before = transferCount();
        mvc.perform(post("/transfers").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").isNotEmpty());
        assertEquals(before, transferCount());
    }

    @Test
    void rejectsMissingCustomer() throws Exception {
        mvc.perform(post("/transfers").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerId\":999999,\"recipientId\":1,\"amount\":100}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Customer does not exist."));
    }

    @ParameterizedTest
    @ValueSource(longs = {3, 999999})
    void rejectsAnotherCustomersRecipientOrMissingRecipient(long recipientId) throws Exception {
        mvc.perform(post("/transfers").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerId\":1,\"recipientId\":" + recipientId + ",\"amount\":100}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Recipient")));
    }

    @Test
    void returnsNotFoundForMissingTransfer() throws Exception {
        mvc.perform(get("/transfers/999999")).andExpect(status().isNotFound());
    }

    @Test
    void cancelsPendingTransferAndPersistsStatus() throws Exception {
        mvc.perform(patch("/transfers/1/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        entityManager.flush();
        entityManager.clear();
        mvc.perform(get("/transfers/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        assertEquals("CANCELLED", jdbc.queryForObject("SELECT status FROM transfers WHERE id=1", String.class));
        mvc.perform(patch("/transfers/1/cancel")).andExpect(status().isConflict());
    }

    @ParameterizedTest
    @ValueSource(longs = {3, 5, 6})
    void refusesToCancelNonPendingTransfer(long id) throws Exception {
        String before = jdbc.queryForObject("SELECT status FROM transfers WHERE id=?", String.class, id);
        mvc.perform(patch("/transfers/" + id + "/cancel"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Only PENDING transfers can be cancelled."));
        assertEquals(before, jdbc.queryForObject("SELECT status FROM transfers WHERE id=?", String.class, id));
    }

    @Test
    void returnsNotFoundWhenCancellingMissingTransfer() throws Exception {
        mvc.perform(patch("/transfers/999999/cancel")).andExpect(status().isNotFound());
    }

    @Test
    void listsOnlyCustomersTransfersNewestFirst() throws Exception {
        OffsetDateTime sameTime = OffsetDateTime.parse("2026-01-01T12:00:00Z");
        jdbc.update("UPDATE transfers SET created_at=? WHERE customer_id=1", sameTime);
        jdbc.update("UPDATE transfers SET created_at=? WHERE id=1", sameTime.plusMinutes(1));
        mvc.perform(get("/customers/1/transfers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(6))
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[1].id").value(6))
                .andExpect(jsonPath("$[2].id").value(5))
                .andExpect(jsonPath("$[5].id").value(2));
    }

    @ParameterizedTest
    @CsvSource({"PENDING,2", "PAID,2", "FAILED,1", "CANCELLED,1"})
    void filtersByStatus(String filter, int count) throws Exception {
        mvc.perform(get("/customers/1/transfers").param("status", filter))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(count))
                .andExpect(jsonPath("$[0].status").value(filter));
    }

    @Test
    void returnsEmptyListForCustomerWithoutTransfers() throws Exception {
        mvc.perform(get("/customers/3/transfers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void returnsNotFoundForMissingCustomer() throws Exception {
        mvc.perform(get("/customers/999999/transfers")).andExpect(status().isNotFound());
    }

    @Test
    void rejectsUnknownStatus() throws Exception {
        mvc.perform(get("/customers/1/transfers").param("status", "UNKNOWN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Status")));
    }

    @Test
    void rejectsMissingRequestBody() throws Exception {
        mvc.perform(post("/transfers").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/transfers/abc", "/transfers/0", "/transfers/-1",
        "/customers/abc/transfers", "/customers/0/transfers"})
    void rejectsInvalidPathId(String path) throws Exception {
        mvc.perform(get(path)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    private long transferCount() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM transfers", Long.class);
    }

    @Test
    void servesDashboard() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl("index.html"));
        mvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(containsString("Transfer workspace")));
        mvc.perform(get("/app.js")).andExpect(status().isOk());
    }

    @Test
    void exposesAuthoritativeTransferRules() throws Exception {
        mvc.perform(get("/workspace/options"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currency").value("USD"))
                .andExpect(jsonPath("$.minimumAmount").value(10))
                .andExpect(jsonPath("$.maximumAmount").value(1000))
                .andExpect(jsonPath("$.amountStep").value(0.01))
                .andExpect(jsonPath("$.initialStatus").value("PENDING"))
                .andExpect(jsonPath("$.statuses.length()").value(4));
    }

    @Test
    void customerLookupReflectsDatabaseChanges() throws Exception {
        jdbc.update("UPDATE customers SET name=? WHERE id=1", "Updated customer name");
        mvc.perform(get("/customers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].name").value("Updated customer name"));
    }

    @Test
    void recipientLookupIsScopedToCustomer() throws Exception {
        mvc.perform(get("/customers/1/recipients"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[1].id").value(2));
        mvc.perform(get("/customers/2/recipients"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(3));
        mvc.perform(get("/customers/999999/recipients")).andExpect(status().isNotFound());
        mvc.perform(get("/customers/0/recipients")).andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @CsvSource({"10.00,2.00,12.00", "50.00,2.00,52.00", "66.67,2.00,68.67",
        "100.00,3.00,103.00", "1000.00,30.00,1030.00", "100.50,3.02,103.52"})
    void quotesFeesWithoutCreatingTransfer(String amount, double fee, double total) throws Exception {
        long before = transferCount();
        mvc.perform(post("/transfers/quote").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":" + amount + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fee").value(fee))
                .andExpect(jsonPath("$.total").value(total));
        assertEquals(before, transferCount());
    }

    @ParameterizedTest
    @ValueSource(strings = {"9.99", "1000.01", "100.001", "null"})
    void rejectsInvalidQuote(String amount) throws Exception {
        mvc.perform(post("/transfers/quote").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":" + amount + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void reportsWhetherTransferCanBeCancelled() throws Exception {
        mvc.perform(get("/transfers/1")).andExpect(jsonPath("$.cancellable").value(true));
        mvc.perform(get("/transfers/3")).andExpect(jsonPath("$.cancellable").value(false));
    }

    @Test
    void pendingReportUsesLiveJoinedDataAndAgeFilter() throws Exception {
        OffsetDateTime now = OffsetDateTime.now(java.time.ZoneOffset.UTC);
        jdbc.update("UPDATE transfers SET created_at=?", now);
        jdbc.update("UPDATE transfers SET created_at=? WHERE id=1", now.minusHours(2));
        jdbc.update("UPDATE recipients SET name=? WHERE id=1", "Updated recipient name");
        mvc.perform(get("/reports/pending"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rows.length()").value(1))
                .andExpect(jsonPath("$.rows[0].id").value(1))
                .andExpect(jsonPath("$.rows[0].recipientName").value("Updated recipient name"))
                .andExpect(jsonPath("$.rows[0].total").value(12));
    }

    @Test
    void monthlyReportUsesUtcBoundariesAndIncludesZeroActivity() throws Exception {
        OffsetDateTime start = OffsetDateTime.now(java.time.ZoneOffset.UTC)
                .withDayOfMonth(1).truncatedTo(java.time.temporal.ChronoUnit.DAYS);
        jdbc.update("UPDATE transfers SET created_at=?", start.minusSeconds(1));
        jdbc.update("UPDATE transfers SET created_at=? WHERE id IN (1,4)", start);
        jdbc.update("UPDATE transfers SET created_at=? WHERE id=8", start.plusMonths(1));
        mvc.perform(get("/reports/monthly"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rows.length()").value(3))
                .andExpect(jsonPath("$.rows[0].customerName").value("Tariro Moyo"))
                .andExpect(jsonPath("$.rows[0].amount").value(110))
                .andExpect(jsonPath("$.rows[0].fee").value(5))
                .andExpect(jsonPath("$.rows[1].amount").value(0))
                .andExpect(jsonPath("$.rows[2].amount").value(0));
    }

    @Test
    void reportsCustomersWithoutTransfers() throws Exception {
        mvc.perform(get("/reports/inactive"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rows.length()").value(1))
                .andExpect(jsonPath("$.rows[0].customerName").value("Rudo Ncube"));
        mvc.perform(get("/reports/unknown")).andExpect(status().isNotFound());
    }
}
