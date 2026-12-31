package com.urbanmove.shared;

import java.util.ArrayList;
import java.util.List;
import software.amazon.awssdk.services.eventbridge.EventBridgeClient;
import software.amazon.awssdk.services.eventbridge.model.PutEventsRequest;
import software.amazon.awssdk.services.eventbridge.model.PutEventsRequestEntry;
import software.amazon.awssdk.services.eventbridge.model.PutEventsResponse;

public final class FakeEventBridgeClient implements EventBridgeClient {

  private final List<PutEventsRequest> calls = new ArrayList<>();
  private int refused;

  public void refuse(int events) {
    refused = events;
  }

  @Override
  public PutEventsResponse putEvents(PutEventsRequest request) {
    calls.add(request);
    return PutEventsResponse.builder().failedEntryCount(refused).build();
  }

  public List<Integer> eventsPerCall() {
    return calls.stream().map(call -> call.entries().size()).toList();
  }

  public List<PutEventsRequestEntry> sent() {
    return calls.stream().flatMap(call -> call.entries().stream()).toList();
  }

  @Override
  public String serviceName() {
    return "events";
  }

  @Override
  public void close() {}
}
