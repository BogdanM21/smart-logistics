package com.smartlogistics.planning;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.smartlogistics.common.BusinessException;
import com.smartlogistics.fleet.repository.VehicleRepository;
import com.smartlogistics.network.entity.*;
import com.smartlogistics.network.repository.RoadNetworkVersionRepository;
import com.smartlogistics.planning.dto.DayRequests;
import com.smartlogistics.planning.entity.*;
import com.smartlogistics.planning.repository.*;
import com.smartlogistics.planning.service.DayService;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class DayServiceTest {
  @Test
  void dayRequiresPublishedNetworkBeforeAnySave() {
    var days = mock(PlanningDayRepository.class);
    var networks = mock(RoadNetworkVersionRepository.class);
    when(networks.findById(9L))
        .thenReturn(Optional.of(new RoadNetworkVersion(new Location("DEPOT", "D", true))));
    var service =
        new DayService(
            days,
            networks,
            mock(VehicleRepository.class),
            mock(VehicleAvailabilityRepository.class));
    assertEquals(
        "NETWORK_NOT_PUBLISHED",
        assertThrows(
                BusinessException.class,
                () -> service.create(new DayRequests.Create(LocalDate.of(2030, 1, 1), 9L)))
            .getCode());
    verifyNoInteractions(days);
  }

  @Test
  void sealedDayAndStaleRevisionAreRejected() {
    var day =
        new PlanningDay(
            LocalDate.of(2030, 1, 1), new RoadNetworkVersion(new Location("DEPOT", "D", true)));
    day.bump();
    assertThrows(BusinessException.class, () -> DayService.revision(day, 0));
    day.seal(3L);
    assertThrows(BusinessException.class, () -> DayService.open(day));
  }
}
