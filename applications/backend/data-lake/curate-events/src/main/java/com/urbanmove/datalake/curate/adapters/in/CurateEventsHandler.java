package com.urbanmove.datalake.curate.adapters.in;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.urbanmove.datalake.curate.configuration.EventCuratorFactory;
import com.urbanmove.datalake.curate.ports.in.EventCurator;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class CurateEventsHandler
    implements RequestHandler<Map<String, Object>, List<String>> {

  private final EventCurator curator;

  public CurateEventsHandler() {
    this(EventCuratorFactory.fromEnvironment().curator());
  }

  CurateEventsHandler(EventCurator curator) {
    this.curator = curator;
  }

  @Override
  public List<String> handleRequest(Map<String, Object> event, Context context) {
    return curate(event).stream().map(LocalDate::toString).toList();
  }

  private List<LocalDate> curate(Map<String, Object> event) {
    return new DayWindowRequest(event).window()
        .map(curator::rebuild)
        .orElseGet(curator::refreshRecentDays);
  }
}
