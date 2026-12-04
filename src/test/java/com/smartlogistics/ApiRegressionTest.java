package com.smartlogistics;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ApiRegressionTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void verifyTestDatabase() {
        assertEquals("smart_logistics_test",
                jdbcTemplate.queryForObject(
                        "SELECT DATABASE()", String.class));
    }

    @Test
    void shouldCreateAndFindLocationAndRejectDuplicate() throws Exception {
        String body = """
                {
                    "code": "TEST-BG",
                    "name": "Beograd"
                }
                """;

        String uri = mockMvc.perform(post("/api/v1/locations")
                        .contentType("application/json")
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andReturn().getResponse().getHeader("Location");

        mockMvc.perform(get(uri))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("TEST-BG"));

        mockMvc.perform(post("/api/v1/locations")
                        .contentType("application/json")
                        .content(body))
                .andExpect(status().isConflict());
    }

    @Test
    void shouldCreateAndUpdateVehicleAndRejectStaleVersion() throws Exception {
        String body = """
                {
                    "registration": "TEST-001",
                    "capacityG": 1000000,
                    "fixedCost": 1000,
                    "costPerKm": 10
                }
                """;

        String uri = mockMvc.perform(post("/api/v1/vehicles")
                        .contentType("application/json")
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.version").value(0))
                .andExpect(header().exists("Location"))
                .andReturn().getResponse().getHeader("Location");

        String update = """
                {
                    "registration": "TEST-001",
                    "capacityG": 2000000,
                    "fixedCost": 1000,
                    "costPerKm": 10,
                    "version": 0
                }
                """;

        mockMvc.perform(put(uri)
                        .contentType("application/json")
                        .content(update))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.capacityG").value(2000000));

        mockMvc.perform(put(uri)
                        .contentType("application/json")
                        .content(update))
                .andExpect(status().isConflict());
    }

    @Test
    void shouldCreateAndFindDraftNetwork() throws Exception {
        Long depotId = jdbcTemplate.queryForObject(
                "SELECT id FROM location WHERE code = 'DEPOT'",
                Long.class);

        String uri = mockMvc.perform(post("/api/v1/networks")
                        .contentType("application/json")
                        .content("""
                                {"depotLocationId": %d}
                                """.formatted(depotId)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andReturn().getResponse().getHeader("Location");

        mockMvc.perform(get(uri))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DRAFT"));
    }
}