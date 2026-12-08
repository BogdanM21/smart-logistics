package com.smartlogistics.planning.service;

import com.smartlogistics.common.BusinessException;
import com.smartlogistics.fleet.repository.VehicleRepository;
import com.smartlogistics.network.entity.NetworkStatus;
import com.smartlogistics.network.repository.RoadNetworkVersionRepository;
import com.smartlogistics.planning.dto.*;
import com.smartlogistics.planning.entity.*;
import com.smartlogistics.planning.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
public class DayService {
  private final PlanningDayRepository days;
  private final RoadNetworkVersionRepository networks;
  private final VehicleRepository vehicles;
  private final VehicleAvailabilityRepository offers;

  public DayService(
      PlanningDayRepository days,
      RoadNetworkVersionRepository networks,
      VehicleRepository vehicles,
      VehicleAvailabilityRepository offers) {
    this.days = days;
    this.networks = networks;
    this.vehicles = vehicles;
    this.offers = offers;
  }

  public DayResponse create(DayRequests.Create request) {
    var network =
        networks
            .findById(request.networkVersionId())
            .orElseThrow(() -> BusinessException.missing("Network"));
    if (network.getStatus() != NetworkStatus.PUBLISHED)
      throw BusinessException.conflict("NETWORK_NOT_PUBLISHED", "Day requires a published network");
    return response(days.saveAndFlush(new PlanningDay(request.serviceDate(), network)));
  }

  @Transactional(readOnly = true)
  public DayResponse find(Long id) {
    return response(days.findById(id).orElseThrow(() -> BusinessException.missing("Day")));
  }

  public AvailabilityResponse offer(Long dayId, Long vehicleId, DayRequests.Offer request) {
    PlanningDay day = lock(dayId);
    open(day);
    revision(day, request.expectedInputRevision());
    var vehicle =
        vehicles.findById(vehicleId).orElseThrow(() -> BusinessException.missing("Vehicle"));
    if (!vehicle.isActive())
      throw BusinessException.conflict("VEHICLE_INACTIVE", "Vehicle is inactive");
    var existing = offers.findByDay_IdAndVehicle_Id(dayId, vehicleId);
    boolean created = existing.isEmpty();
    var offer = existing.orElseGet(() -> new VehicleAvailability(day, vehicle));
    if ((created || !offer.isEnabled())
        && offers.findAllByDay_IdAndEnabledTrueOrderById(dayId).size() >= 30)
      throw BusinessException.conflict("DAY_VEHICLE_LIMIT", "At most 30 enabled vehicles");
    offer.configure(
        request.capacityG(), request.fixedCost(), request.costPerKm(), request.maxRouteDurationS());
    offers.saveAndFlush(offer);
    day.bump();
    return response(offer, created);
  }

  @Transactional(readOnly = true)
  public AvailabilityResponse availability(Long dayId, Long vehicleId) {
    return response(
        offers
            .findByDay_IdAndVehicle_Id(dayId, vehicleId)
            .orElseThrow(() -> BusinessException.missing("Availability")),
        false);
  }

  public void disable(Long dayId, Long vehicleId, long expectedRevision) {
    PlanningDay day = lock(dayId);
    open(day);
    revision(day, expectedRevision);
    var offer =
        offers
            .findByDay_IdAndVehicle_Id(dayId, vehicleId)
            .orElseThrow(() -> BusinessException.missing("Availability"));
    if (offer.isEnabled()) {
      offer.disable();
      day.bump();
    }
  }

  public PlanningDay lock(Long id) {
    return days.lockById(id).orElseThrow(() -> BusinessException.missing("Day"));
  }

  public static void open(PlanningDay day) {
    if (day.getState() != DayState.OPEN)
      throw BusinessException.conflict("DAY_NOT_OPEN", "Day must be OPEN");
  }

  public static void revision(PlanningDay day, long expected) {
    if (day.getInputRevision() != expected)
      throw BusinessException.conflict("INPUT_REVISION_STALE", "Planning inputs changed");
  }

  private DayResponse response(PlanningDay d) {
    return new DayResponse(
        d.getId(),
        d.getServiceDate(),
        d.getNetwork().getId(),
        d.getState().name(),
        d.getInputRevision(),
        d.getActivePlanId());
  }

  private AvailabilityResponse response(VehicleAvailability a, boolean created) {
    return new AvailabilityResponse(
        a.getId(),
        a.getDay().getId(),
        a.getVehicle().getId(),
        a.getRegistration(),
        a.getCapacityG(),
        a.getFixedCost(),
        a.getCostPerKm(),
        a.getMaxRouteDurationS(),
        a.isEnabled(),
        a.getDay().getInputRevision(),
        created);
  }
}
