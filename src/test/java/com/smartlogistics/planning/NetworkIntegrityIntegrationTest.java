package com.smartlogistics.planning;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.smartlogistics.common.BusinessException;
import com.smartlogistics.network.dto.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataAccessException;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
class NetworkIntegrityIntegrationTest extends IntegrationSupport {
  @Autowired MockMvc mvc;

  @Test
  void mysqlRejectsCrossVersionSelfLoopDuplicateAndNonpositiveEdges() {
    var s = scenario();
    Long depot = jdbc.queryForObject("SELECT id FROM location WHERE code='DEPOT'", Long.class);
    Long network = networks.create(new CreateNetworkRequest(depot)).id();
    networks.updateGraph(
        network,
        new UpdateNetworkGraphRequest(
            List.of(depot, s.a()), List.of(new RoadEdgeRequest(depot, s.a(), 100L, 10L))));
    Long d =
        jdbc.queryForObject(
            "SELECT id FROM network_node WHERE network_version_id=? AND location_id=?",
            Long.class,
            network,
            depot);
    Long a =
        jdbc.queryForObject(
            "SELECT id FROM network_node WHERE network_version_id=? AND location_id=?",
            Long.class,
            network,
            s.a());
    Long foreign =
        jdbc.queryForObject(
            "SELECT id FROM network_node WHERE network_version_id=? AND location_id=?",
            Long.class,
            s.network(),
            depot);
    for (long[] invalid :
        List.of(
            new long[] {foreign, a, 1, 1, 1452},
            new long[] {d, d, 1, 1, 3819},
            new long[] {d, a, 1, 1, 1062},
            new long[] {a, d, 0, 1, 3819},
            new long[] {a, d, 1, 0, 3819},
            new long[] {a, d, -1, 1, 3819})) {
      var failure =
          assertThrows(
              DataAccessException.class,
              () ->
                  jdbc.update(
                      "INSERT INTO"
                          + " road_edge(network_version_id,from_node_id,to_node_id,distance_m,duration_s)"
                          + " VALUES (?,?,?,?,?)",
                      network,
                      invalid[0],
                      invalid[1],
                      invalid[2],
                      invalid[3]));
      Throwable sql = failure;
      while (!(sql instanceof java.sql.SQLException) && sql.getCause() != null)
        sql = sql.getCause();
      assertEquals(invalid[4], assertInstanceOf(java.sql.SQLException.class, sql).getErrorCode());
      assertEquals(
          1,
          jdbc.queryForObject(
              "SELECT COUNT(*) FROM road_edge WHERE network_version_id=?", Integer.class, network));
    }
  }

  @Test
  void multiplePublishedVersionsKeepSystemDepotAndMissingDepotCannotPublish() throws Exception {
    var s = scenario();
    Long depot = jdbc.queryForObject("SELECT id FROM location WHERE code='DEPOT'", Long.class);
    Long second = networks.create(new CreateNetworkRequest(depot)).id();
    networks.updateGraph(second, new UpdateNetworkGraphRequest(List.of(depot, s.a()), List.of()));
    assertEquals(depot, networks.publish(second).depotLocationId());
    assertEquals(depot, networks.findById(s.network()).depotLocationId());
    Long invalid = networks.create(new CreateNetworkRequest(depot)).id();
    networks.updateGraph(invalid, new UpdateNetworkGraphRequest(List.of(s.a()), List.of()));
    assertEquals(
        400, assertThrows(BusinessException.class, () -> networks.publish(invalid)).getStatus());
    assertEquals("DRAFT", networks.findById(invalid).status().name());
    mvc.perform(
            post("/api/v1/locations")
                .contentType("application/json")
                .content("{\"code\":\"DEPOT\",\"name\":\"Duplicate\"}"))
        .andExpect(status().isConflict());
    assertEquals(
        depot, jdbc.queryForObject("SELECT id FROM location WHERE code='DEPOT'", Long.class));
  }
}
