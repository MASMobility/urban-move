package com.urbanmove.datalake.validate.application;

import static java.util.function.Predicate.not;
import static java.util.stream.Collectors.groupingBy;

import com.urbanmove.datalake.shared.domain.model.EventFile;
import com.urbanmove.datalake.shared.domain.model.LakeZone;
import com.urbanmove.datalake.validate.domain.model.CheckedEvent;
import com.urbanmove.datalake.validate.domain.model.RejectedCheckedEvent;
import com.urbanmove.datalake.validate.domain.model.TrustedCheckedEvent;
import com.urbanmove.datalake.validate.domain.rules.OccurrenceLimit;
import com.urbanmove.datalake.validate.ports.in.FileValidator;
import com.urbanmove.datalake.validate.ports.out.CheckedEventWriter;
import com.urbanmove.datalake.validate.ports.out.EventChecker;
import com.urbanmove.shared.ports.out.ActivityLog;
import com.urbanmove.shared.ports.out.ObjectReader;
import java.util.List;
import java.util.Optional;

public record RawFileValidator(
    ObjectReader source,
    EventChecker checker,
    OccurrenceLimit limit,
    CheckedEventWriter writer,
    ActivityLog log)
    implements FileValidator {

  private static final String FROM_THE_FUTURE = "occurredAt is later than the time it arrived";

  @Override
  public void validate(String rawKey) {
    EventFile raw = EventFile.parse(rawKey);
    List<CheckedEvent> events = source.read(rawKey).lines().map(this::check).toList();
    writeByDayOfOccurrence(raw, only(TrustedCheckedEvent.class, events));
    setAside(raw, only(RejectedCheckedEvent.class, events));
  }

  private CheckedEvent check(String line) {
    return switch (checker.check(line)) {
      case TrustedCheckedEvent event when limit.isExceededBy(event) ->
          event.rejectedFor(FROM_THE_FUTURE, line);
      case CheckedEvent event -> event;
    };
  }

  private static <E> List<E> only(Class<E> kind, List<CheckedEvent> events) {
    return events.stream().filter(kind::isInstance).map(kind::cast).toList();
  }

  private void writeByDayOfOccurrence(EventFile raw, List<TrustedCheckedEvent> trusted) {
    trusted.stream()
        .collect(groupingBy(TrustedCheckedEvent::day))
        .forEach(
            (day, events) ->
                writer.writeTrusted(raw.copyTo(LakeZone.TRUSTED, day, events.size()), events));
  }

  private void setAside(EventFile raw, List<RejectedCheckedEvent> rejected) {
    rejected.forEach(event -> logRejection(raw, event));
    Optional.of(rejected)
        .filter(not(List::isEmpty))
        .ifPresent(events -> writer.writeRejected(rejectedCopyOf(raw, events.size()), events));
  }

  private static EventFile rejectedCopyOf(EventFile raw, int events) {
    return raw.copyTo(LakeZone.REJECTED, raw.day(), events);
  }

  private void logRejection(EventFile raw, RejectedCheckedEvent event) {
    log.warn("Event rejected: %s file=%s".formatted(event.summary(), raw.key()));
  }
}
