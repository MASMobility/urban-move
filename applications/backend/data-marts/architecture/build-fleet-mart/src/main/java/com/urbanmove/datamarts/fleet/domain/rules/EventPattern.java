package com.urbanmove.datamarts.fleet.domain.rules;

import com.urbanmove.datamarts.fleet.domain.model.FleetEvent;
import com.urbanmove.datamarts.fleet.domain.model.FleetEventDetails;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;

public record EventPattern(String type, Predicate<FleetEventDetails> condition) {

  public static EventPattern on(String type) {
    return new EventPattern(type, anyDetails -> true);
  }

  public EventPattern withStatus(String status) {
    return with(FleetEventDetails::status, status);
  }

  public EventPattern withReason(String reason) {
    return with(FleetEventDetails::reason, reason);
  }

  public EventPattern withTask(String taskType) {
    return with(FleetEventDetails::taskType, taskType);
  }

  public boolean matches(FleetEvent event) {
    return type.equals(event.type()) && condition.test(event.details());
  }

  private EventPattern with(Function<FleetEventDetails, Optional<String>> field, String expected) {
    return new EventPattern(
        type, details -> field.apply(details).equals(Optional.of(expected)));
  }
}
