package com.smartlogistics.planning;

import static org.junit.jupiter.api.Assertions.*;

import com.smartlogistics.fleet.dto.*;
import com.smartlogistics.fleet.service.VehicleService;
import com.smartlogistics.network.dto.*;
import com.smartlogistics.network.service.*;
import com.smartlogistics.planning.dto.*;
import com.smartlogistics.planning.entity.Priority;
import com.smartlogistics.planning.service.*;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
abstract class IntegrationSupport {
  @Autowired protected LocationService locations;
  @Autowired protected VehicleService vehicles;
  @Autowired protected RoadNetworkService networks;
  @Autowired protected DayService days;
  @Autowired protected ShipmentService shipments;
  @Autowired protected PlanningService planning;
  @Autowired protected PlanningDataService data;
  @Autowired protected ExecutionService execution;
  @Autowired protected JdbcTemplate jdbc;
  @Autowired protected org.springframework.transaction.PlatformTransactionManager testTransactions;

  protected record Scenario(Long network, Long day, Long a, Long b, Long vehicle) {}

  @BeforeEach
  void isolatedTestDatabase() {
    assertEquals("smart_logistics_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
  }

  protected String unique() {
    return UUID.randomUUID().toString().replace("-", "").substring(0, 12);
  }

  protected Scenario scenario() {
    Long depot = jdbc.queryForObject("SELECT id FROM location WHERE code='DEPOT'", Long.class);
    Long a = locations.create(new CreateLocationRequest("A" + unique(), "Synthetic A")).id();
    Long b = locations.create(new CreateLocationRequest("B" + unique(), "Synthetic B")).id();
    Long network = networks.create(new CreateNetworkRequest(depot)).id();
    networks.updateGraph(
        network,
        new UpdateNetworkGraphRequest(
            List.of(depot, a, b),
            List.of(
                new RoadEdgeRequest(depot, a, 10000L, 1200L),
                    new RoadEdgeRequest(a, depot, 10000L, 1200L),
                new RoadEdgeRequest(depot, b, 8000L, 960L),
                    new RoadEdgeRequest(b, depot, 8000L, 960L),
                new RoadEdgeRequest(a, b, 4000L, 480L), new RoadEdgeRequest(b, a, 4000L, 480L))));
    networks.publish(network);
    Long day = newDay(network);
    Long vehicle =
        vehicles
            .create(
                new CreateVehicleRequest(
                    "V" + unique(), 1000000L, new BigDecimal("1000"), new BigDecimal("10")))
            .id();
    days.offer(
        day,
        vehicle,
        new DayRequests.Offer(1000000L, new BigDecimal("1000"), new BigDecimal("10"), 28800L, 0L));
    return new Scenario(network, day, a, b, vehicle);
  }

  protected Long newDay(Long network) {
    return days.create(
            new DayRequests.Create(
                com.smartlogistics.testsupport.TestDates.next(jdbc, testTransactions), network))
        .id();
  }

  protected ShipmentResponse parcel(Scenario s, Long destination, long weight) {
    return shipments.create(
        new ShipmentRequests.Create("S" + unique(), s.day(), destination, weight, Priority.NORMAL));
  }
}
