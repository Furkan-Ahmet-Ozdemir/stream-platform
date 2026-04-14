package com.opcd.gateway.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class HealthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void healthEndpoint_returnsGatewayUpAndDownstreamStatuses() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gateway").value("UP"))
                .andExpect(jsonPath("$.userService").exists())
                .andExpect(jsonPath("$.userService.status").exists())
                .andExpect(jsonPath("$.movieService").exists())
                .andExpect(jsonPath("$.movieService.status").exists());
    }

    @Test
    void healthEndpoint_reportsDownWhenServicesUnavailable() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userService.status").value("DOWN"))
                .andExpect(jsonPath("$.movieService.status").value("DOWN"));
    }
}
