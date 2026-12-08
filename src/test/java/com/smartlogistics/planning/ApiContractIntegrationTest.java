package com.smartlogistics.planning;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
class ApiContractIntegrationTest extends IntegrationSupport {
  @Autowired MockMvc mvc;

  @Test
  void shipmentCommandsRequireVersionAndSourceDay() throws Exception {
    var s = scenario();
    var p = parcel(s, s.a(), 100);
    mvc.perform(
            post("/api/v1/shipments/" + p.id() + "/cancel")
                .contentType("application/json")
                .content("{}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    mvc.perform(
            post("/api/v1/shipments/" + p.id() + "/reschedule")
                .contentType("application/json")
                .content("{\"expectedVersion\":0,\"targetDayId\":1}"))
        .andExpect(status().isBadRequest());
    mvc.perform(get("/api/v1/shipments").param("size", "101")).andExpect(status().isBadRequest());
  }

  @Test
  void generateLocationAndConfirmContract() throws Exception {
    var s = scenario();
    parcel(s, s.a(), 100);
    String uri =
        mvc.perform(post("/api/v1/planning-days/" + s.day() + "/plans"))
            .andExpect(status().isCreated())
            .andExpect(header().exists("Location"))
            .andExpect(jsonPath("$.status").value("DRAFT"))
            .andReturn()
            .getResponse()
            .getHeader("Location");
    mvc.perform(get(uri))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.routes[0].legs").isArray());
    mvc.perform(
            post(uri + "/confirm")
                .contentType("application/json")
                .content("{\"acceptPartial\":false}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("CONFIRMED"));
  }
}
