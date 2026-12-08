package com.smartlogistics.planning.engine;

import java.math.*;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import static com.smartlogistics.planning.engine.PlanningModel.*;

/** Recomputes integrity from input/edge paths; never calls the greedy optimizer. */
public final class PlanValidator {
    public void validate(Input input,Result result) {
        Map<Long,Vehicle> vehicles=input.vehicles().stream().collect(Collectors.toMap(Vehicle::availabilityId,Function.identity()));
        Map<Long,Parcel> parcels=input.parcels().stream().collect(Collectors.toMap(Parcel::id,Function.identity()));
        Map<Long,Edge> edges=input.graph().edges().stream().collect(Collectors.toMap(Edge::id,Function.identity()));
        Map<Long,Outcome> outcomes=new HashMap<>();
        for(Outcome o:result.outcomes()) {
            require(parcels.containsKey(o.shipmentId()) && outcomes.put(o.shipmentId(),o)==null,"Duplicate/unknown outcome");
            if(o.availabilityId()==null) require(o.reason()!=null && o.destinationId()==null,"Missing unassigned reason");
            else require(o.reason()==null && Objects.equals(o.destinationId(),parcels.get(o.shipmentId()).destinationId()),"Invalid assignment");
        }
        require(outcomes.size()==parcels.size(),"Missing shipment outcome");
        Set<Long> usedOffers=new HashSet<>(),assigned=new HashSet<>();
        long totalDistance=0;BigDecimal totalCost=BigDecimal.ZERO;
        for(Route route:result.routes()) {
            Vehicle vehicle=vehicles.get(route.availabilityId());
            require(vehicle!=null && usedOffers.add(route.availabilityId()),"Unknown/duplicate vehicle route");
            require(!route.stops().isEmpty() && !route.shipmentIds().isEmpty(),"Empty route");
            require(new HashSet<>(route.stops()).size()==route.stops().size() && !route.stops().contains(input.graph().depotId()),"Duplicate/depot stop");
            long weight=0;Set<Long> destinations=new HashSet<>();
            for(long id:route.shipmentIds()) {
                Parcel parcel=parcels.get(id);Outcome outcome=outcomes.get(id);
                require(parcel!=null && assigned.add(id) && outcome!=null
                        && Objects.equals(outcome.availabilityId(),route.availabilityId()),"Duplicate or inconsistent assignment");
                destinations.add(parcel.destinationId());weight=Math.addExact(weight,parcel.weightG());
            }
            require(destinations.equals(new HashSet<>(route.stops())),"Wrong route destinations");
            require(weight==route.weightG() && weight<=vehicle.capacityG(),"Wrong/exceeded weight");
            require(route.legs().size()==route.stops().size()+1,"Missing route leg");
            long from=input.graph().depotId(),distance=0,duration=Math.multiplyExact((long)route.stops().size(),input.serviceTimeS());
            for(int i=0;i<route.legs().size();i++) {
                Leg leg=route.legs().get(i);long to=i<route.stops().size()?route.stops().get(i):input.graph().depotId();
                require(leg.from()==from && leg.to()==to,"Wrong leg endpoints");
                long cursor=from,legDistance=0,legDuration=0;
                for(long edgeId:leg.edgeIds()) {
                    Edge edge=edges.get(edgeId);require(edge!=null && edge.from()==cursor,"Invalid directed path");
                    cursor=edge.to();legDistance=Math.addExact(legDistance,edge.distanceM());legDuration=Math.addExact(legDuration,edge.durationS());
                }
                require(cursor==to && legDistance==leg.distanceM() && legDuration==leg.durationS(),"Path/totals mismatch");
                distance=Math.addExact(distance,legDistance);duration=Math.addExact(duration,legDuration);from=to;
            }
            BigDecimal cost=vehicle.fixedCost().add(BigDecimal.valueOf(distance).divide(BigDecimal.valueOf(1000))
                    .multiply(vehicle.costPerKm())).setScale(2,RoundingMode.HALF_UP);
            require(distance==route.distanceM() && duration==route.durationS() && duration<=vehicle.maxRouteDurationS()
                    && cost.compareTo(route.cost())==0,"Route cost/time totals mismatch");
            totalDistance=Math.addExact(totalDistance,distance);totalCost=totalCost.add(cost);
        }
        for(Outcome o:outcomes.values()) require((o.availabilityId()!=null)==assigned.contains(o.shipmentId()),"Orphan assignment");
        require(totalDistance==result.distanceM() && totalCost.compareTo(result.totalCost())==0,"Plan totals mismatch");
    }
    private void require(boolean valid,String message){if(!valid) throw new IllegalStateException(message);}
}
