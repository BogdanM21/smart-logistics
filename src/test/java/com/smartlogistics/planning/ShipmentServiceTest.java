package com.smartlogistics.planning;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.smartlogistics.common.BusinessException;
import com.smartlogistics.network.entity.*;
import com.smartlogistics.network.repository.*;
import com.smartlogistics.planning.dto.ShipmentRequests;
import com.smartlogistics.planning.entity.*;
import com.smartlogistics.planning.repository.ShipmentRepository;
import com.smartlogistics.planning.service.*;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ShipmentServiceTest {
  @Test
  void staleCancelDoesNotChangeStatusOrDayRevision() {
    var days = mock(DayService.class);
    var repo = mock(ShipmentRepository.class);
    var day = mock(PlanningDay.class);
    var shipment = new Shipment("S", day, new Location("A", "A", true), 100, Priority.HIGH);
    when(repo.findDayId(1L)).thenReturn(Optional.of(9L));
    when(days.lock(9L)).thenReturn(day);
    when(repo.findById(1L)).thenReturn(Optional.of(shipment));
    var service =
        new ShipmentService(
            days, repo, mock(LocationRepository.class), mock(NetworkNodeRepository.class));
    assertEquals(
        "SHIPMENT_STALE",
        assertThrows(
                BusinessException.class, () -> service.cancel(1L, new ShipmentRequests.Cancel(5L)))
            .getCode());
    assertEquals(ShipmentStatus.READY, shipment.getStatus());
    verify(day, never()).bump();
    verify(repo, never()).flush();
  }
}
