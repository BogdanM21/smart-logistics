package com.smartlogistics.planning.engine;

import java.math.BigDecimal;
import java.util.*;

public final class PlanningModel {
    private PlanningModel() {}
    public enum Priority { HIGH, NORMAL, LOW }
    public enum Reason { NO_AVAILABLE_VEHICLE, EXCEEDS_ALL_VEHICLE_CAPACITIES, NO_ROUND_TRIP_PATH,
        EXCEEDS_ALL_COMPATIBLE_ROUTE_LIMITS, NO_FEASIBLE_INSERTION }
    public record Edge(long id,long from,long to,long distanceM,long durationS) {}
    public record Graph(long networkId,long depotId,Set<Long> nodes,List<Edge> edges) {
        public Graph {
            nodes=Set.copyOf(nodes);edges=List.copyOf(edges);
            if(nodes.isEmpty() || nodes.size()>1000 || edges.size()>5000 || !nodes.contains(depotId)
                    || nodes.stream().anyMatch(n->n<=0)) throw new IllegalArgumentException("Invalid graph nodes/limits");
            Set<Long> ids=new HashSet<>(); Set<List<Long>> pairs=new HashSet<>();
            for(Edge e:edges) if(e.id()<=0 || !ids.add(e.id()) || !pairs.add(List.of(e.from(),e.to()))
                    || !nodes.contains(e.from()) || !nodes.contains(e.to()) || e.from()==e.to()
                    || e.distanceM()<=0 || e.distanceM()>10_000_000 || e.durationS()<=0 || e.durationS()>86_400)
                throw new IllegalArgumentException("Invalid directed edge");
        }
    }
    public record Vehicle(long availabilityId,long vehicleId,String registration,long capacityG,
                          BigDecimal fixedCost,BigDecimal costPerKm,long maxRouteDurationS) {}
    public record Parcel(long id,String reference,long destinationId,String destinationCode,String destinationName,
                         long weightG,Priority priority) {}
    public record Input(long dayId,long inputRevision,Graph graph,List<Vehicle> vehicles,List<Parcel> parcels,int serviceTimeS) {
        public Input {
            vehicles=List.copyOf(vehicles);parcels=List.copyOf(parcels);
            if(vehicles.size()>30 || parcels.size()>100 || serviceTimeS<0 || serviceTimeS>3600)
                throw new IllegalArgumentException("Planning limits exceeded");
            Set<Long> offers=new HashSet<>(),vehicleIds=new HashSet<>(),parcelIds=new HashSet<>();
            for(Vehicle v:vehicles) if(v.availabilityId()<=0 || !offers.add(v.availabilityId()) || !vehicleIds.add(v.vehicleId())
                    || v.capacityG()<=0 || v.capacityG()>40_000_000 || v.fixedCost().signum()<0 || v.costPerKm().signum()<0
                    || v.fixedCost().compareTo(new BigDecimal("1000000"))>0 || v.costPerKm().compareTo(new BigDecimal("1000000"))>0
                    || v.maxRouteDurationS()<=0 || v.maxRouteDurationS()>57600)
                throw new IllegalArgumentException("Invalid daily vehicle");
            for(Parcel p:parcels) if(p.id()<=0 || !parcelIds.add(p.id()) || p.priority()==null
                    || p.destinationId()==graph.depotId() || !graph.nodes().contains(p.destinationId())
                    || p.weightG()<=0 || p.weightG()>40_000_000) throw new IllegalArgumentException("Invalid parcel");
        }
    }
    public record Metric(long distanceM,long durationS) {}
    public record Path(boolean reachable,long distanceM,long durationS,List<Long> edgeIds) {
        public Path {edgeIds=List.copyOf(edgeIds);}
    }
    public record Leg(long from,long to,long distanceM,long durationS,List<Long> edgeIds) {
        public Leg {edgeIds=List.copyOf(edgeIds);}
    }
    public record Route(long availabilityId,List<Long> stops,List<Long> shipmentIds,List<Leg> legs,
                        long weightG,long distanceM,long durationS,BigDecimal cost) {
        public Route {stops=List.copyOf(stops);shipmentIds=List.copyOf(shipmentIds);legs=List.copyOf(legs);}
    }
    public record Outcome(long shipmentId,Long availabilityId,Long destinationId,Reason reason) {}
    public record Result(List<Route> routes,List<Outcome> outcomes,long distanceM,BigDecimal totalCost) {
        public Result {routes=List.copyOf(routes);outcomes=List.copyOf(outcomes);}
    }
}
