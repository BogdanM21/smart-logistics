package com.smartlogistics.planning.engine;

import java.math.*;
import java.util.*;
import static com.smartlogistics.planning.engine.PlanningModel.*;

/** Simple full-route candidate evaluation; does not claim O(1) insertion updates or optimality. */
public final class GreedyPlanner {
    public static final String VERSION="greedy-insertion-v1";
    private record Totals(long distance,long duration,BigDecimal cost) {}
    private static final class Work {
        final Vehicle vehicle;
        List<Long> stops=new ArrayList<>();final List<Long> shipments=new ArrayList<>();
        long weight;Totals totals=new Totals(0,0,BigDecimal.ZERO.setScale(2));
        Work(Vehicle v){vehicle=v;}
    }
    private record Candidate(Work route,List<Long> stops,Totals totals,int position,
                             BigDecimal deltaCost,long deltaDistance,long deltaDuration) {}
    public Result generate(Input input) {
        Dijkstra paths=new Dijkstra(input.graph());
        List<Work> work=input.vehicles().stream().sorted(Comparator.comparingLong(Vehicle::vehicleId)).map(Work::new).toList();
        List<Outcome> outcomes=new ArrayList<>();
        List<Parcel> parcels=input.parcels().stream().sorted(Comparator.comparing(Parcel::priority)
                .thenComparing(Comparator.comparingLong(Parcel::weightG).reversed()).thenComparingLong(Parcel::id)).toList();
        Comparator<Candidate> order=Comparator.comparing(Candidate::deltaCost).thenComparingLong(Candidate::deltaDistance)
                .thenComparingLong(Candidate::deltaDuration).thenComparingLong(c->c.route().vehicle.vehicleId())
                .thenComparingInt(Candidate::position);
        for(Parcel parcel:parcels) {
            Candidate best=null;
            for(Work route:work) {
                if(Math.addExact(route.weight,parcel.weightG())>route.vehicle.capacityG()) continue;
                int existing=route.stops.indexOf(parcel.destinationId());
                int start=existing>=0?existing:0,end=existing>=0?existing:route.stops.size();
                for(int position=start;position<=end;position++) {
                    List<Long> stops=new ArrayList<>(route.stops);
                    if(existing<0) stops.add(position,parcel.destinationId());
                    Totals totals=evaluate(input,paths,route.vehicle,stops);
                    if(totals==null || totals.duration()>route.vehicle.maxRouteDurationS()) continue;
                    Candidate candidate=new Candidate(route,stops,totals,position,totals.cost().subtract(route.totals.cost()),
                            totals.distance()-route.totals.distance(),totals.duration()-route.totals.duration());
                    if(best==null || order.compare(candidate,best)<0) best=candidate;
                }
            }
            if(best==null) outcomes.add(new Outcome(parcel.id(),null,null,reason(input,paths,parcel)));
            else {
                Work route=best.route();route.stops=best.stops();route.totals=best.totals();
                route.weight=Math.addExact(route.weight,parcel.weightG());route.shipments.add(parcel.id());
                outcomes.add(new Outcome(parcel.id(),route.vehicle.availabilityId(),parcel.destinationId(),null));
            }
        }
        List<Route> routes=new ArrayList<>();long distance=0;BigDecimal cost=BigDecimal.ZERO.setScale(2);
        for(Work route:work) if(!route.shipments.isEmpty()) {
            List<Leg> legs=new ArrayList<>();long from=input.graph().depotId();
            List<Long> ends=new ArrayList<>(route.stops);ends.add(input.graph().depotId());
            for(long to:ends){Path p=paths.path(from,to);legs.add(new Leg(from,to,p.distanceM(),p.durationS(),p.edgeIds()));from=to;}
            routes.add(new Route(route.vehicle.availabilityId(),route.stops,route.shipments,legs,route.weight,
                    route.totals.distance(),route.totals.duration(),route.totals.cost()));
            distance=Math.addExact(distance,route.totals.distance());cost=cost.add(route.totals.cost());
        }
        outcomes.sort(Comparator.comparingLong(Outcome::shipmentId));
        return new Result(routes,outcomes,distance,cost);
    }
    private Totals evaluate(Input input,Dijkstra paths,Vehicle vehicle,List<Long> stops) {
        long distance=0,duration=Math.multiplyExact(stops.size(),(long)input.serviceTimeS()),from=input.graph().depotId();
        List<Long> ends=new ArrayList<>(stops);ends.add(input.graph().depotId());
        for(long to:ends) {
            var metric=paths.metric(from,to);if(metric.isEmpty()) return null;
            distance=Math.addExact(distance,metric.get().distanceM());duration=Math.addExact(duration,metric.get().durationS());from=to;
        }
        BigDecimal cost=vehicle.fixedCost().add(BigDecimal.valueOf(distance,3).multiply(vehicle.costPerKm())).setScale(2,RoundingMode.HALF_UP);
        return new Totals(distance,duration,cost);
    }
    private Reason reason(Input input,Dijkstra paths,Parcel parcel) {
        if(input.vehicles().isEmpty()) return Reason.NO_AVAILABLE_VEHICLE;
        var compatible=input.vehicles().stream().filter(v->v.capacityG()>=parcel.weightG()).toList();
        if(compatible.isEmpty()) return Reason.EXCEEDS_ALL_VEHICLE_CAPACITIES;
        if(paths.metric(input.graph().depotId(),parcel.destinationId()).isEmpty()
                || paths.metric(parcel.destinationId(),input.graph().depotId()).isEmpty()) return Reason.NO_ROUND_TRIP_PATH;
        if(compatible.stream().noneMatch(v->evaluate(input,paths,v,List.of(parcel.destinationId())).duration()<=v.maxRouteDurationS()))
            return Reason.EXCEEDS_ALL_COMPATIBLE_ROUTE_LIMITS;
        return Reason.NO_FEASIBLE_INSERTION;
    }
}
