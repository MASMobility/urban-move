package com.urbanmove.shared.adapters.out;

import com.urbanmove.shared.adapters.JsonSerializer;
import com.urbanmove.shared.domain.model.DomainEvent;
import com.urbanmove.shared.ports.out.EventPublisher;
import java.util.List;
import java.util.Optional;
import software.amazon.awssdk.services.eventbridge.EventBridgeClient;
import software.amazon.awssdk.services.eventbridge.model.PutEventsRequestEntry;

public record EventBridgeEventPublisher(
    EventBridgeClient client, String busName, EventProducer producer) implements EventPublisher {

  private static final int EVENTS_PER_CALL = 10;

  @Override
  public void publish(List<DomainEvent> events) {
    BatchSplitter.split(events, EVENTS_PER_CALL).forEach(this::send);
  }

  private void send(List<DomainEvent> events) {
    List<PutEventsRequestEntry> entries = events.stream().map(this::entryOf).toList();
    Optional.of(client.putEvents(request -> request.entries(entries)))
        .filter(response -> response.failedEntryCount() == 0)
        .orElseThrow(() -> new IllegalStateException("The bus did not accept every event"));
  }

  private PutEventsRequestEntry entryOf(DomainEvent event) {
    return PutEventsRequestEntry.builder()
        .eventBusName(busName)
        .source(producer.source())
        .detailType(event.type())
        .detail(JsonSerializer.write(EventDetail.of(event, producer)))
        .build();
  }
}
