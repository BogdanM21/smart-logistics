package com.smartlogistics.planning;

import static com.smartlogistics.planning.engine.PlanningModel.*;
import static org.junit.jupiter.api.Assertions.*;

import com.smartlogistics.planning.engine.*;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.Test;

class EngineTest {
  static Graph graph() {
    List<Edge> edges = new ArrayList<>();
    long id = 1;
    for (long[] link :
        List.of(
            new long[] {1, 2, 10},
            new long[] {2, 3, 4},
            new long[] {1, 3, 20},
            new long[] {1, 4, 8},
            new long[] {3, 4, 6})) {
      edges.add(new Edge(id++, link[0], link[1], link[2] * 1000, link[2] * 120));
      edges.add(new Edge(id++, link[1], link[0], link[2] * 1000, link[2] * 120));
    }
    return new Graph(1, 1, Set.of(1L, 2L, 3L, 4L, 5L), edges);
  }

  static Vehicle vehicle(long id, long capacity) {
    return new Vehicle(
        id,
        id,
        "V" + id,
        capacity,
        new BigDecimal(id == 1 ? "1000" : "1200"),
        new BigDecimal("10"),
        28800);
  }

  static Parcel parcel(long id, long dest, long weight, Priority priority) {
    return new Parcel(id, "S" + id, dest, "C" + dest, "Location " + dest, weight, priority);
  }

  static Input input(List<Vehicle> vehicles, List<Parcel> parcels) {
    return new Input(1, 0, graph(), vehicles, parcels, 600);
  }

  @Test
  void referenceOracleAndInputImmutability() {
    var in =
        input(
            List.of(vehicle(1, 1000000), vehicle(2, 600000)),
            List.of(
                parcel(1, 2, 600000, Priority.HIGH),
                parcel(2, 3, 400000, Priority.NORMAL),
                parcel(3, 4, 500000, Priority.LOW)));
    var result = new GreedyPlanner().generate(in);
    new PlanValidator().validate(in, result);
    assertEquals(44000, result.distanceM());
    assertEquals(new BigDecimal("2640.00"), result.totalCost());
    var v1 =
        result.routes().stream().filter(r -> r.availabilityId() == 1).findFirst().orElseThrow();
    var v2 =
        result.routes().stream().filter(r -> r.availabilityId() == 2).findFirst().orElseThrow();
    assertEquals(1000000, v1.weightG());
    assertEquals(28000, v1.distanceM());
    assertEquals(4560, v1.durationS());
    assertEquals(new BigDecimal("1280.00"), v1.cost());
    assertEquals(16000, v2.distanceM());
    assertEquals(2520, v2.durationS());
    assertEquals(new BigDecimal("1360.00"), v2.cost());
    assertEquals(result, new GreedyPlanner().generate(in));
    assertEquals(3, in.parcels().size());
    assertThrows(UnsupportedOperationException.class, () -> in.parcels().clear());
  }

  @Test
  void shortestPathTieAndIsolation() {
    var paths = new Dijkstra(graph());
    var p = paths.path(1, 3);
    assertEquals(14000, p.distanceM());
    assertEquals(1680, p.durationS());
    assertEquals(List.of(7L, 10L), p.edgeIds());
    assertFalse(paths.path(1, 5).reachable());
    assertEquals(0, paths.path(1, 1).distanceM());
  }

  @Test
  void noVehicleOverweightAndIsolatedHaveDistinctReasons() {
    assertEquals(
        Reason.NO_AVAILABLE_VEHICLE,
        new GreedyPlanner()
            .generate(input(List.of(), List.of(parcel(1, 2, 1, Priority.HIGH))))
            .outcomes()
            .getFirst()
            .reason());
    assertEquals(
        Reason.EXCEEDS_ALL_VEHICLE_CAPACITIES,
        new GreedyPlanner()
            .generate(
                input(List.of(vehicle(1, 1000000)), List.of(parcel(1, 2, 1100000, Priority.HIGH))))
            .outcomes()
            .getFirst()
            .reason());
    assertEquals(
        Reason.NO_ROUND_TRIP_PATH,
        new GreedyPlanner()
            .generate(
                input(List.of(vehicle(1, 1000000)), List.of(parcel(1, 5, 100000, Priority.HIGH))))
            .outcomes()
            .getFirst()
            .reason());
  }

  @Test
  void sameDestinationHasOneStopAndOneServiceTime() {
    var in =
        input(
            List.of(vehicle(1, 1000000)),
            List.of(parcel(1, 2, 500000, Priority.NORMAL), parcel(2, 2, 500000, Priority.NORMAL)));
    var result = new GreedyPlanner().generate(in);
    new PlanValidator().validate(in, result);
    assertEquals(1, result.routes().getFirst().stops().size());
    assertEquals(3000, result.routes().getFirst().durationS());
  }

  @Test
  void durationBoundaryAndNoReturn() {
    var v = new Vehicle(1, 1, "V", 1000, BigDecimal.ZERO, BigDecimal.ONE, 3000);
    assertEquals(
        1,
        new GreedyPlanner()
            .generate(input(List.of(v), List.of(parcel(1, 2, 1, Priority.HIGH))))
            .routes()
            .size());
    v = new Vehicle(1, 1, "V", 1000, BigDecimal.ZERO, BigDecimal.ONE, 2999);
    assertEquals(
        Reason.EXCEEDS_ALL_COMPATIBLE_ROUTE_LIMITS,
        new GreedyPlanner()
            .generate(input(List.of(v), List.of(parcel(1, 2, 1, Priority.HIGH))))
            .outcomes()
            .getFirst()
            .reason());
    var g = new Graph(1, 1, Set.of(1L, 2L), List.of(new Edge(1, 1, 2, 10, 10)));
    assertFalse(new Dijkstra(g).path(2, 1).reachable());
  }

  @Test
  void validatorRejectsMissingDuplicateAndFabricatedTotals() {
    var in = input(List.of(vehicle(1, 1000000)), List.of(parcel(1, 2, 1, Priority.HIGH)));
    var result = new GreedyPlanner().generate(in);
    assertThrows(
        IllegalStateException.class,
        () ->
            new PlanValidator()
                .validate(
                    in,
                    new Result(
                        result.routes(), List.of(), result.distanceM(), result.totalCost())));
    assertThrows(
        IllegalStateException.class,
        () ->
            new PlanValidator()
                .validate(
                    in,
                    new Result(
                        result.routes(),
                        List.of(result.outcomes().getFirst(), result.outcomes().getFirst()),
                        result.distanceM(),
                        result.totalCost())));
    assertThrows(
        IllegalStateException.class,
        () ->
            new PlanValidator()
                .validate(
                    in, new Result(result.routes(), result.outcomes(), 1, result.totalCost())));
  }

  @Test
  void randomShortestDistancesMatchIndependentFloydWarshall() {
    Random random = new Random(71023);
    for (int trial = 0; trial < 40; trial++) {
      int n = 6;
      long[][] d = new long[n][n], t = new long[n][n];
      List<Edge> links = new ArrayList<>();
      long id = 1;
      for (int i = 0; i < n; i++) {
        Arrays.fill(d[i], 1000000000);
        Arrays.fill(t[i], 1000000000);
        d[i][i] = 0;
        t[i][i] = 0;
      }
      for (int i = 0; i < n; i++)
        for (int j = 0; j < n; j++)
          if (i != j && random.nextBoolean()) {
            long meters = random.nextInt(20) + 1, seconds = random.nextInt(20) + 1;
            links.add(new Edge(id++, i + 1, j + 1, meters, seconds));
            d[i][j] = meters;
            t[i][j] = seconds;
          }
      for (int k = 0; k < n; k++)
        for (int i = 0; i < n; i++)
          for (int j = 0; j < n; j++) {
            long nd = d[i][k] + d[k][j], nt = t[i][k] + t[k][j];
            if (nd < d[i][j] || (nd == d[i][j] && nt < t[i][j])) {
              d[i][j] = nd;
              t[i][j] = nt;
            }
          }
      Dijkstra paths = new Dijkstra(new Graph(1, 1, Set.of(1L, 2L, 3L, 4L, 5L, 6L), links));
      for (int i = 0; i < n; i++)
        for (int j = 0; j < n; j++) {
          var p = paths.path(i + 1, j + 1);
          assertEquals(d[i][j] < 1000000000, p.reachable());
          if (p.reachable()) {
            assertEquals(d[i][j], p.distanceM());
            assertEquals(t[i][j], p.durationS());
          }
        }
    }
  }

  @Test
  void priorityAndRemainingCapacityProduceDeterministicNoInsertionReason() {
    var in =
        input(
            List.of(vehicle(1, 1000)),
            List.of(parcel(1, 2, 600, Priority.LOW), parcel(2, 3, 600, Priority.HIGH)));
    var result = new GreedyPlanner().generate(in);
    new PlanValidator().validate(in, result);
    assertEquals(
        Reason.NO_FEASIBLE_INSERTION,
        result.outcomes().stream()
            .filter(o -> o.shipmentId() == 1)
            .findFirst()
            .orElseThrow()
            .reason());
    assertNull(
        result.outcomes().stream()
            .filter(o -> o.shipmentId() == 2)
            .findFirst()
            .orElseThrow()
            .reason());
  }

  @Test
  void completeRouteCostUsesHalfUpOnce() {
    var graph =
        new Graph(
            1, 1, Set.of(1L, 2L), List.of(new Edge(1, 1, 2, 2, 10), new Edge(2, 2, 1, 2, 10)));
    var v = new Vehicle(1, 1, "V", 100, BigDecimal.ZERO, new BigDecimal("1.25"), 1000);
    var in = new Input(1, 0, graph, List.of(v), List.of(parcel(1, 2, 1, Priority.HIGH)), 0);
    var result = new GreedyPlanner().generate(in);
    new PlanValidator().validate(in, result);
    assertEquals(new BigDecimal("0.01"), result.totalCost());
  }

  @Test
  void validatorRejectsFabricatedLegAndOvercapacity() {
    var in = input(List.of(vehicle(1, 1000000)), List.of(parcel(1, 2, 100, Priority.HIGH)));
    var result = new GreedyPlanner().generate(in);
    var route = result.routes().getFirst();
    var leg = route.legs().getFirst();
    var brokenLeg =
        new Leg(leg.from(), leg.to(), leg.distanceM() + 1, leg.durationS(), leg.edgeIds());
    var broken =
        new Route(
            route.availabilityId(),
            route.stops(),
            route.shipmentIds(),
            List.of(brokenLeg, route.legs().getLast()),
            route.weightG(),
            route.distanceM(),
            route.durationS(),
            route.cost());
    assertThrows(
        IllegalStateException.class,
        () ->
            new PlanValidator()
                .validate(
                    in,
                    new Result(
                        List.of(broken),
                        result.outcomes(),
                        result.distanceM(),
                        result.totalCost())));
    var small = input(List.of(vehicle(1, 99)), in.parcels());
    assertThrows(IllegalStateException.class, () -> new PlanValidator().validate(small, result));
  }

  @Test
  void invalidGraphAndEmptyInputAreExplicit() {
    assertThrows(
        IllegalArgumentException.class,
        () -> new Graph(1, 1, Set.of(1L, 2L), List.of(new Edge(1, 1, 2, -1, 1))));
    var in = input(List.of(), List.of());
    var result = new GreedyPlanner().generate(in);
    new PlanValidator().validate(in, result);
    assertTrue(result.routes().isEmpty());
    assertEquals(new BigDecimal("0.00"), result.totalCost());
  }
}
