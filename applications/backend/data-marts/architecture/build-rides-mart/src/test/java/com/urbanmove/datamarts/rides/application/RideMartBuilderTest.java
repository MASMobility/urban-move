package com.urbanmove.datamarts.rides.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.urbanmove.datamarts.rides.adapters.out.AthenaRideReader;
import com.urbanmove.datamarts.rides.adapters.out.NeptuneRideGraph;
import com.urbanmove.datamarts.shared.FakeAthenaClient;
import com.urbanmove.shared.adapters.JsonDeserializer;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.neptunedata.NeptunedataClient;
import software.amazon.awssdk.services.neptunedata.model.ExecuteOpenCypherQueryRequest;
import software.amazon.awssdk.services.neptunedata.model.ExecuteOpenCypherQueryResponse;

class RideMartBuilderTest {

  private final FakeAthenaClient athena =
      new FakeAthenaClient(
          "ride_id", "from_zone_id", "to_zone_id", "vehicle_id", "user_id", "started_at",
          "finished_at", "duration_min", "cost_cents", "distance_km");
  private final RecordingNeptunedataClient neptune = new RecordingNeptunedataClient();

  @Test
  void theZonesAreAddedBeforeTheRidesThatJoinThem() {
    ride("ride-1", "zone-b", "zone-a");

    build();

    assertEquals(3, neptune.requests.size());
    assertTrue(neptune.requests.get(0).openCypherQuery().contains("MERGE (:Zone"));
    assertTrue(neptune.requests.get(1).openCypherQuery().contains("DELETE old"));
    assertTrue(neptune.requests.get(2).openCypherQuery().contains("MERGE (origin)-[trip:RIDE"));
  }

  @Test
  void aRideCarriesItsZonesItsDayAndItsNumbers() {
    ride("ride-1", "zone-b", "zone-a");

    build();

    JsonNode parameters = neptune.parametersOf(0);
    assertEquals("[\"zone-a\",\"zone-b\"]", parameters.path("zones").toString());
    JsonNode ride = parameters.path("rides").path(0);
    assertEquals("zone-b", ride.path("from").asText());
    assertEquals("2026-12-13", ride.path("day").asText());
    assertEquals(20.5, ride.path("durationMin").asDouble());
    assertEquals("350", ride.path("costCents").toString());
    assertTrue(ride.path("distanceKm").isNull());
  }

  @Test
  void manyRidesAreSentInBatches() {
    IntStream.range(0, 201).forEach(id -> ride("ride-" + id, "zone-a", "zone-b"));

    build();

    assertEquals(6, neptune.requests.size());
    assertEquals(1, neptune.parametersOf(5).path("rides").size());
  }

  @Test
  void aDayWithoutRidesDoesNotCallNeptune() {
    build();

    assertEquals(List.of(), neptune.requests);
  }

  private void build() {
    new RideMartBuilder(new AthenaRideReader(athena.lakeReader()), new NeptuneRideGraph(neptune))
        .build(List.of(LocalDate.of(2026, 12, 13)));
  }

  private void ride(String rideId, String from, String to) {
    athena.row(
        rideId, from, to, "vehicle-1", "user-1", "2026-12-12T23:50:00Z", "2026-12-13T00:10:30Z",
        "20.5", "350", null);
  }

  private static final class RecordingNeptunedataClient implements NeptunedataClient {
    final List<ExecuteOpenCypherQueryRequest> requests = new ArrayList<>();

    @Override
    public ExecuteOpenCypherQueryResponse executeOpenCypherQuery(
        ExecuteOpenCypherQueryRequest request) {
      requests.add(request);
      return ExecuteOpenCypherQueryResponse.builder().build();
    }

    JsonNode parametersOf(int request) {
      return JsonDeserializer.read(requests.get(request).parameters());
    }

    @Override
    public String serviceName() {
      return "neptune-db";
    }

    @Override
    public void close() {}
  }
}
