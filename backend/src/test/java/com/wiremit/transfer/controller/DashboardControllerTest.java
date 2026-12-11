package com.wiremit.transfer.controller;

import com.wiremit.transfer.exception.ApiExceptionHandler;
import com.wiremit.transfer.service.DashboardService;
import com.wiremit.transfer.service.FeeCalculator;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.CannotCreateTransactionException;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DashboardControllerTest {

    @Test
    void returnsClearServiceUnavailableResponseWhenDatabaseTransactionCannotStart() throws Exception {
        DashboardService dashboard = mock(DashboardService.class);
        when(dashboard.customers()).thenThrow(new CannotCreateTransactionException("Database connection failed"));
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new DashboardController(dashboard, new FeeCalculator()))
                .setControllerAdvice(new ApiExceptionHandler()).build();

        mvc.perform(get("/customers"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value("Database is temporarily unavailable."));
    }
}
