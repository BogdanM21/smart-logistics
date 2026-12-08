package com.smartlogistics.planning;

import static org.junit.jupiter.api.Assertions.*;

import com.smartlogistics.fleet.dto.CreateVehicleRequest;
import com.smartlogistics.planning.dto.DayRequests;
import com.smartlogistics.planning.engine.*;
import com.smartlogistics.planning.service.PlanningParameters;
import jakarta.validation.Validation;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class InputBoundsTest {
  @Test
  void dtoMassTariffDurationAndServiceBoundsAreExact() {
    try (var factory = Validation.buildDefaultValidatorFactory()) {
      var v = factory.getValidator();
      for (long capacity : new long[] {1, 40000000})
        assertTrue(
            v.validate(
                    new CreateVehicleRequest(
                        "V",
                        capacity,
                        new BigDecimal("1000000.00"),
                        new BigDecimal("1000000.0000")))
                .isEmpty());
      for (long capacity : new long[] {-1, 0, 40000001})
        assertFalse(
            v.validate(new CreateVehicleRequest("V", capacity, BigDecimal.ZERO, BigDecimal.ZERO))
                .isEmpty());
      for (String invalid : new String[] {"-0.01", "1000000.01", "1.001"})
        assertFalse(
            v.validate(new CreateVehicleRequest("V", 1L, new BigDecimal(invalid), BigDecimal.ZERO))
                .isEmpty());
      assertFalse(
          v.validate(new CreateVehicleRequest("V", 1L, BigDecimal.ZERO, new BigDecimal("0.00001")))
              .isEmpty());
      for (long duration : new long[] {1, 57600})
        assertTrue(
            v.validate(new DayRequests.Offer(1L, BigDecimal.ZERO, BigDecimal.ZERO, duration, 0L))
                .isEmpty());
      for (long duration : new long[] {-1, 0, 57601})
        assertFalse(
            v.validate(new DayRequests.Offer(1L, BigDecimal.ZERO, BigDecimal.ZERO, duration, 0L))
                .isEmpty());
      var parameters = new PlanningParameters();
      for (int duration : new int[] {0, 3600}) {
        parameters.setServiceTimeS(duration);
        assertTrue(v.validate(parameters).isEmpty());
      }
      parameters.setServiceTimeS(-1);
      assertFalse(v.validate(parameters).isEmpty());
      parameters.setServiceTimeS(3601);
      assertFalse(v.validate(parameters).isEmpty());
    }
  }

  @Test
  void oneGramAboveCapacityIsNotSplitOrAssigned() {
    var in =
        EngineTest.input(
            List.of(EngineTest.vehicle(1, 1000)),
            List.of(EngineTest.parcel(1, 2, 1001, PlanningModel.Priority.HIGH)));
    var result = new GreedyPlanner().generate(in);
    new PlanValidator().validate(in, result);
    assertTrue(result.routes().isEmpty());
    assertEquals(
        PlanningModel.Reason.EXCEEDS_ALL_VEHICLE_CAPACITIES, result.outcomes().getFirst().reason());
  }
}
