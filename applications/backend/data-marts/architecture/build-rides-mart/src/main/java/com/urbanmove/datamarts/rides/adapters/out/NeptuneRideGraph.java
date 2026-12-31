package com.urbanmove.datamarts.rides.adapters.out;

import com.urbanmove.datamarts.rides.domain.model.FinishedRide;
import com.urbanmove.datamarts.rides.ports.out.RideGraph;
import com.urbanmove.shared.adapters.JsonSerializer;
import com.urbanmove.shared.adapters.ResourceReader;
import com.urbanmove.shared.adapters.out.BatchSplitter;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import software.amazon.awssdk.services.neptunedata.NeptunedataClient;

public record NeptuneRideGraph(NeptunedataClient neptune) implements RideGraph {

  private static final int BATCH_SIZE = 200;
  private static final String ADD_ZONES = ResourceReader.read("/add-zones.cypher");
  private static final String REMOVE_MOVED_RIDES =
      ResourceReader.read("/remove-moved-rides.cypher");
  private static final String ADD_RIDES = ResourceReader.read("/add-rides.cypher");

  @Override
  public void connect(List<FinishedRide> rides) {
    BatchSplitter.split(rides, BATCH_SIZE).forEach(this::connectBatch);
  }

  private void connectBatch(List<FinishedRide> rides) {
    Map<String, Object> parameters = Map.of("zones", zonesOf(rides), "rides", edgesOf(rides));
    Stream.of(ADD_ZONES, REMOVE_MOVED_RIDES, ADD_RIDES)
        .forEachOrdered(statement -> run(statement, JsonSerializer.write(parameters)));
  }

  private void run(String statement, String parameters) {
    neptune.executeOpenCypherQuery(
        request -> request.openCypherQuery(statement).parameters(parameters));
  }

  private static List<String> zonesOf(List<FinishedRide> rides) {
    return rides.stream()
        .flatMap(ride -> Stream.of(ride.fromZoneId(), ride.toZoneId()))
        .distinct()
        .sorted()
        .toList();
  }

  private static List<RideEdge> edgesOf(List<FinishedRide> rides) {
    return rides.stream().map(RideEdge::of).toList();
  }
}
