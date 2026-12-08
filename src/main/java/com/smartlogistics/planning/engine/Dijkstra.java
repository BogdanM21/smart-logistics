package com.smartlogistics.planning.engine;

import java.util.*;
import static com.smartlogistics.planning.engine.PlanningModel.*;

/** Lexicographic shortest paths; predecessor trees are cached per source, not all pair paths. */
public final class Dijkstra {
    private final Graph graph;
    private final Map<Long,List<Edge>> adjacency=new HashMap<>();
    private final Map<Long,Tree> trees=new HashMap<>();
    private record Entry(long node,long distance,long duration) {}
    private record Tree(Map<Long,Metric> metrics,Map<Long,Edge> predecessors) {}
    public Dijkstra(Graph graph) {
        this.graph=graph;
        for(Edge e:graph.edges()) adjacency.computeIfAbsent(e.from(),k->new ArrayList<>()).add(e);
        adjacency.values().forEach(list->list.sort(Comparator.comparingLong(Edge::to).thenComparingLong(Edge::id)));
    }
    public Optional<Metric> metric(long from,long to) {
        if(!graph.nodes().contains(from) || !graph.nodes().contains(to)) throw new IllegalArgumentException("Unknown path endpoint");
        return Optional.ofNullable(trees.computeIfAbsent(from,this::calculate).metrics().get(to));
    }
    public Path path(long from,long to) {
        var metric=metric(from,to);
        if(metric.isEmpty()) return new Path(false,0,0,List.of());
        List<Long> ids=new ArrayList<>();long current=to;
        while(current!=from){Edge e=trees.get(from).predecessors().get(current);ids.add(e.id());current=e.from();}
        Collections.reverse(ids);
        return new Path(true,metric.get().distanceM(),metric.get().durationS(),ids);
    }
    private Tree calculate(long source) {
        Map<Long,Metric> best=new HashMap<>();Map<Long,Edge> previous=new HashMap<>();
        PriorityQueue<Entry> queue=new PriorityQueue<>(Comparator.comparingLong(Entry::distance)
                .thenComparingLong(Entry::duration).thenComparingLong(Entry::node));
        best.put(source,new Metric(0,0));queue.add(new Entry(source,0,0));
        while(!queue.isEmpty()) {
            Entry current=queue.remove();Metric known=best.get(current.node());
            if(current.distance()!=known.distanceM() || current.duration()!=known.durationS()) continue;
            for(Edge e:adjacency.getOrDefault(current.node(),List.of())) {
                long distance=Math.addExact(current.distance(),e.distanceM());
                long duration=Math.addExact(current.duration(),e.durationS());
                Metric old=best.get(e.to());
                if(old==null || distance<old.distanceM() || (distance==old.distanceM() && duration<old.durationS())) {
                    best.put(e.to(),new Metric(distance,duration));previous.put(e.to(),e);
                    queue.add(new Entry(e.to(),distance,duration));
                }
            }
        }
        return new Tree(best,previous);
    }
}
