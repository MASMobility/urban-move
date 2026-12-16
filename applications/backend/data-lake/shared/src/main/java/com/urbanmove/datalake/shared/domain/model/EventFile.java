package com.urbanmove.datalake.shared.domain.model;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record EventFile(LakeZone zone, LocalDate day, String eventType, int events, String id) {

  private static final Pattern EVENT_TYPE = Pattern.compile("[A-Za-z0-9]+");
  private static final Pattern KEY =
      Pattern.compile(
          "(?<zone>[a-z]+)/events/day=(?<day>[0-9-]{10})/event_type=(?<type>[A-Za-z0-9]+)/(?<events>\\d+)-(?<id>[0-9a-f-]+)\\.json");

  public EventFile {
    if (!EVENT_TYPE.matcher(eventType).matches()) {
      throw new IllegalArgumentException("Not a valid event type: " + eventType);
    }
  }

  public static EventFile parse(String key) {
    return Optional.of(KEY.matcher(key))
        .filter(Matcher::matches)
        .map(EventFile::from)
        .orElseThrow(() -> new IllegalArgumentException("Not an event file: " + key));
  }

  public static String idOf(List<String> lines) {
    String content = String.join("\n", lines.stream().sorted().toList());
    return UUID.nameUUIDFromBytes(content.getBytes(StandardCharsets.UTF_8)).toString();
  }

  public EventFile copyTo(LakeZone newZone, LocalDate newDay, int newEvents) {
    return new EventFile(newZone, newDay, eventType, newEvents, id);
  }

  public String key() {
    return "%sevent_type=%s/%d-%s.json".formatted(zone.dayPrefix(day), eventType, events, id);
  }

  private static EventFile from(Matcher key) {
    return new EventFile(
        LakeZone.named(key.group("zone")),
        LocalDate.parse(key.group("day")),
        key.group("type"),
        Integer.parseInt(key.group("events")),
        key.group("id"));
  }
}
