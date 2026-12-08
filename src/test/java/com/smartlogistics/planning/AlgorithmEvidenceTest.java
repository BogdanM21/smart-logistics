package com.smartlogistics.planning;

import static com.smartlogistics.planning.engine.PlanningModel.*;
import static org.junit.jupiter.api.Assertions.*;

import com.smartlogistics.planning.engine.*;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.Test;

class AlgorithmEvidenceTest {
  @Test
  void randomReconstructedPathsHaveExactContinuityAndTotals() {
    var random = new Random(92413);
    for (int trial = 0; trial < 30; trial++) {
      List<Edge> edges = new ArrayList<>();
      long id = 1;
      for (long a = 1; a <= 6; a++)
        for (long b = 1; b <= 6; b++)
          if (a != b && random.nextBoolean())
            edges.add(new Edge(id++, a, b, 1 + random.nextInt(30), 1 + random.nextInt(30)));
      var graph = new Graph(1, 1, Set.of(1L, 2L, 3L, 4L, 5L, 6L), edges);
      var paths = new Dijkstra(graph);
      var byId = new HashMap<Long, Edge>();
      edges.forEach(e -> byId.put(e.id(), e));
      for (long a = 1; a <= 6; a++)
        for (long b = 1; b <= 6; b++) {
          var path = paths.path(a, b);
          if (!path.reachable()) continue;
          long cursor = a, meters = 0, seconds = 0;
          for (long edgeId : path.edgeIds()) {
            Edge e = byId.get(edgeId);
            assertNotNull(e);
            assertEquals(cursor, e.from());
            cursor = e.to();
            meters += e.distanceM();
            seconds += e.durationS();
          }
          assertEquals(b, cursor);
          assertEquals(path.distanceM(), meters);
          assertEquals(path.durationS(), seconds);
        }
    }
  }

  @Test
  void equalMetersChooseFasterPathAndEquivalentInputOrderDoesNotMatter() {
    var links =
        List.of(new Edge(1, 1, 2, 3, 100), new Edge(2, 1, 3, 1, 1), new Edge(3, 3, 2, 2, 1));
    var graph = new Graph(1, 1, Set.of(1L, 2L, 3L), links);
    assertEquals(List.of(2L, 3L), new Dijkstra(graph).path(1, 2).edgeIds());
    var reversed = new ArrayList<>(EngineTest.graph().edges());
    Collections.reverse(reversed);
    var input =
        EngineTest.input(
            List.of(EngineTest.vehicle(1, 1000), EngineTest.vehicle(2, 1000)),
            List.of(
                EngineTest.parcel(1, 2, 600, Priority.HIGH),
                EngineTest.parcel(2, 3, 600, Priority.NORMAL)));
    var shuffled =
        new Input(
            input.dayId(),
            input.inputRevision(),
            new Graph(1, 1, input.graph().nodes(), reversed),
            List.of(input.vehicles().getLast(), input.vehicles().getFirst()),
            List.of(input.parcels().getLast(), input.parcels().getFirst()),
            600);
    assertEquals(new GreedyPlanner().generate(input), new GreedyPlanner().generate(shuffled));
  }

  @Test
  void insertionTiesUseDistanceThenDurationThenVehicleThenPosition() {
    for (boolean durationTieBreaker : new boolean[] {false, true}) {
      List<Edge> links = new ArrayList<>();
      long id = 1;
      for (long[] pair :
          List.of(
              new long[] {1, 2, 10, 10},
              new long[] {1, 3, 10, 10},
              new long[] {1, 4, 10, 10},
              new long[] {2, 4, 1, 100},
              new long[] {3, 4, durationTieBreaker ? 1 : 5, 1})) {
        links.add(new Edge(id++, pair[0], pair[1], pair[2], pair[3]));
        links.add(new Edge(id++, pair[1], pair[0], pair[2], pair[3]));
      }
      var v1 = new Vehicle(1, 1, "V1", 1000, BigDecimal.ZERO, BigDecimal.ZERO, 28800);
      var v2 = new Vehicle(2, 2, "V2", 1000, BigDecimal.ZERO, BigDecimal.ZERO, 28800);
      var input =
          new Input(
              1,
              0,
              new Graph(1, 1, Set.of(1L, 2L, 3L, 4L), links),
              List.of(v1, v2),
              List.of(
                  EngineTest.parcel(1, 2, 600, Priority.HIGH),
                  EngineTest.parcel(2, 3, 600, Priority.HIGH),
                  EngineTest.parcel(3, 4, 100, Priority.LOW)),
              0);
      var result = new GreedyPlanner().generate(input);
      new PlanValidator().validate(input, result);
      assertEquals(
          durationTieBreaker ? 2L : 1L,
          result.outcomes().stream()
              .filter(o -> o.shipmentId() == 3)
              .findFirst()
              .orElseThrow()
              .availabilityId());
      assertEquals(
          1L,
          result.outcomes().stream()
              .filter(o -> o.shipmentId() == 1)
              .findFirst()
              .orElseThrow()
              .availabilityId());
      var route =
          result.routes().stream()
              .filter(r -> r.shipmentIds().contains(3L))
              .findFirst()
              .orElseThrow();
      assertEquals(4L, route.stops().getFirst());
    }
  }
}
