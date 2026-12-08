package com.smartlogistics.planning;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.smartlogistics.planning.service.DayService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
class MvcBoundaryIntegrationTest extends IntegrationSupport {
  @Autowired MockMvc mvc;
  @MockitoSpyBean DayService daySpy;

  @Test
  void standardMvcErrorsKeepStatusHeadersAndProblemCode() throws Exception {
    mvc.perform(delete("/api/v1/planning-days/1/vehicles/1"))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    mvc.perform(put("/api/v1/planning-days/1"))
        .andExpect(status().isMethodNotAllowed())
        .andExpect(header().string("Allow", containsString("GET")))
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
    mvc.perform(post("/api/v1/planning-days").contentType("text/plain").content("invalid"))
        .andExpect(status().isUnsupportedMediaType())
        .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
    mvc.perform(post("/api/v1/planning-days").contentType("application/json").content("{"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
  }

  @Test
  void unexpectedFailureIsSanitized() throws Exception {
    doThrow(new IllegalStateException("internal SQL and private diagnostic marker"))
        .when(daySpy)
        .find(99L);
    mvc.perform(get("/api/v1/planning-days/99"))
        .andExpect(status().isInternalServerError())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
        .andExpect(content().string(not(containsString("private diagnostic marker"))))
        .andExpect(content().string(not(containsString("IllegalStateException"))));
  }

  @Test
  void pathAndFilterIdsMustBePositiveWhileMissingResourceStays404() throws Exception {
    for (String path :
        new String[] {
          "/planning-days/0",
          "/planning-days/-1",
          "/planning-days/no-number",
          "/shipments/0",
          "/vehicles/-2",
          "/locations/0",
          "/networks/-1",
          "/plans/0",
          "/shipments?dayId=-1",
          "/shipments?dayId=0",
          "/networks/1/shortest-path?fromLocationId=0&toLocationId=1"
        })
      mvc.perform(get("/api/v1" + path))
          .andExpect(status().isBadRequest())
          .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
          .andExpect(jsonPath("$.code").exists());
    mvc.perform(get("/api/v1/planning-days/9223372036854775807"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("NOT_FOUND"));
  }

  @Test
  void actualConfiguredMapperRejectsFractionalIdsWeightsVersionsAndGraphUnitsWithoutWrites()
      throws Exception {
    var s = scenario();
    var p = parcel(s, s.a(), 100);
    var before = days.find(s.day());
    for (String weight : new String[] {"1.9", "-0.5", "40000000.9"}) {
      String body =
          "{\"reference\":\"fraction-"
              + unique()
              + "\",\"dayId\":"
              + s.day()
              + ",\"destinationLocationId\":"
              + s.a()
              + ",\"weightG\":"
              + weight
              + ",\"priority\":\"NORMAL\"}";
      mvc.perform(post("/api/v1/shipments").contentType("application/json").content(body))
          .andExpect(status().isBadRequest());
    }
    for (String version : new String[] {"0.9", "-0.5"})
      mvc.perform(
              post("/api/v1/shipments/" + p.id() + "/cancel")
                  .contentType("application/json")
                  .content("{\"expectedVersion\":" + version + "}"))
          .andExpect(status().isBadRequest());
    mvc.perform(
            post("/api/v1/planning-days")
                .contentType("application/json")
                .content(
                    "{\"serviceDate\":\"2300-01-01\",\"networkVersionId\":" + s.network() + ".9}"))
        .andExpect(status().isBadRequest());
    mvc.perform(
            post("/api/v1/shipments")
                .contentType("application/json")
                .content(
                    "{\"reference\":\"fraction-id-"
                        + unique()
                        + "\",\"dayId\":"
                        + s.day()
                        + ".9,\"destinationLocationId\":"
                        + s.a()
                        + ",\"weightG\":1,\"priority\":\"NORMAL\"}"))
        .andExpect(status().isBadRequest());
    Long depot = jdbc.queryForObject("SELECT id FROM location WHERE code='DEPOT'", Long.class);
    Long network =
        networks.create(new com.smartlogistics.network.dto.CreateNetworkRequest(depot)).id();
    mvc.perform(
            put("/api/v1/networks/" + network + "/graph")
                .contentType("application/json")
                .content(
                    "{\"locationIds\":["
                        + depot
                        + ","
                        + s.a()
                        + "],\"edges\":[{\"fromLocationId\":"
                        + depot
                        + ",\"toLocationId\":"
                        + s.a()
                        + ",\"distanceM\":1.9,\"durationS\":1}]}"))
        .andExpect(status().isBadRequest());
    assertTrue(networks.findById(network).nodes().isEmpty());
    assertEquals(before, days.find(s.day()));
    assertEquals(p, shipments.get(p.id()));
    assertEquals(
        1,
        jdbc.queryForObject(
            "SELECT COUNT(*) FROM shipment WHERE day_id=?", Integer.class, s.day()));
  }

  @Test
  void missingAndNegativeEditVersionsCannotMutateShipment() throws Exception {
    var s = scenario();
    var p = parcel(s, s.a(), 100);
    var before = days.find(s.day());
    String base =
        "{\"reference\":\"edited\",\"destinationLocationId\":"
            + s.a()
            + ",\"weightG\":1,\"priority\":\"HIGH\"";
    for (String tail : new String[] {"}", ",\"version\":-1}"})
      mvc.perform(
              put("/api/v1/shipments/" + p.id())
                  .contentType("application/json")
                  .content(base + tail))
          .andExpect(status().isBadRequest());
    assertEquals(p, shipments.get(p.id()));
    assertEquals(before, days.find(s.day()));
  }

  @Test
  void dayAndAvailabilityLocationHeadersAndEmpty204AreUsable() throws Exception {
    var s = scenario();
    var date = com.smartlogistics.testsupport.TestDates.next(jdbc, testTransactions);
    String uri =
        mvc.perform(
                post("/api/v1/planning-days")
                    .contentType("application/json")
                    .content(
                        "{\"serviceDate\":\""
                            + date
                            + "\",\"networkVersionId\":"
                            + s.network()
                            + "}"))
            .andExpect(status().isCreated())
            .andExpect(header().exists("Location"))
            .andReturn()
            .getResponse()
            .getHeader("Location");
    mvc.perform(get(uri)).andExpect(status().isOk());
    String shipment =
        mvc.perform(
                post("/api/v1/shipments")
                    .contentType("application/json")
                    .content(
                        "{\"reference\":\"http-"
                            + unique()
                            + "\",\"dayId\":"
                            + s.day()
                            + ",\"destinationLocationId\":"
                            + s.a()
                            + ",\"weightG\":1,\"priority\":\"NORMAL\"}"))
            .andExpect(status().isCreated())
            .andExpect(header().exists("Location"))
            .andReturn()
            .getResponse()
            .getHeader("Location");
    mvc.perform(get(shipment)).andExpect(status().isOk());

    String offer = uri + "/vehicles/" + s.vehicle();
    mvc.perform(
            put(offer)
                .contentType("application/json")
                .content(
                    "{\"capacityG\":1,\"fixedCost\":0,\"costPerKm\":0,\"maxRouteDurationS\":1,\"expectedInputRevision\":0}"))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", offer));
    mvc.perform(get(offer)).andExpect(status().isOk());
    mvc.perform(delete(offer).param("expectedInputRevision", "1"))
        .andExpect(status().isNoContent())
        .andExpect(content().string(""));
  }

  @Test
  void shipmentPagesHaveRealFiltersStableIdsAndTotals() throws Exception {
    var s = scenario();
    var a = parcel(s, s.a(), 10);
    parcel(s, s.b(), 20);
    mvc.perform(
            get("/api/v1/shipments")
                .param("dayId", s.day().toString())
                .param("status", "READY")
                .param("priority", "NORMAL")
                .param("size", "1")
                .param("page", "0"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(2))
        .andExpect(jsonPath("$.items[0].id").value(a.id()));
    mvc.perform(
            get("/api/v1/shipments")
                .param("dayId", s.day().toString())
                .param("status", "CANCELLED"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(0));
    planning.generate(s.day());
    var newest = planning.generate(s.day());
    mvc.perform(
            get("/api/v1/planning-days/" + s.day() + "/plans")
                .param("page", "0")
                .param("size", "1"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(2))
        .andExpect(jsonPath("$.items[0].id").value(newest.id()));
  }
}
