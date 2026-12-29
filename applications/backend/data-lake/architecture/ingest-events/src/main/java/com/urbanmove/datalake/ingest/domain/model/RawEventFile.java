package com.urbanmove.datalake.ingest.domain.model;

import static java.util.stream.Collectors.groupingBy;

import com.urbanmove.datalake.shared.domain.model.EventFile;
import com.urbanmove.datalake.shared.domain.model.LakeZone;
import java.util.List;
import java.util.stream.Stream;

public record RawEventFile(EventPartition partition, List<ArrivedEvent> events) {

  public static List<RawEventFile> groupedFrom(List<ArrivedEvent> events) {
    return events.stream().collect(groupingBy(ArrivedEvent::partition)).entrySet().stream()
        .map(group -> new RawEventFile(group.getKey(), group.getValue()))
        .toList();
  }

  public String key() {
    String id = EventFile.idOf(lines());
    return new EventFile(
            LakeZone.RAW, partition.day(), partition.eventType(), events.size(), id)
        .key();
  }

  public String content() {
    return String.join("\n", lines());
  }

  public Stream<String> deliveryIds() {
    return events.stream().map(ArrivedEvent::deliveryId);
  }

  @Override
  public String toString() {
    return "File with %d events of %s".formatted(events.size(), partition);
  }

  private List<String> lines() {
    return events.stream().map(ArrivedEvent::line).toList();
  }
}
