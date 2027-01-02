package com.urbanmove.datalake.curatetelemetry.adapters.in;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.urbanmove.datalake.shared.adapters.in.DayWindowRequest;
import com.urbanmove.datalake.shared.configuration.EventCuratorFactory;
import com.urbanmove.datalake.shared.domain.model.CuratedDataset;
import com.urbanmove.datalake.shared.ports.in.EventCurator;
import java.util.List;
import java.util.Map;

public final class CurateTelemetryHandler
    implements RequestHandler<Map<String, Object>, List<String>> {

  private final EventCurator curator;

  public CurateTelemetryHandler() {
    this(EventCuratorFactory.curating(CuratedDataset.TELEMETRY).curator());
  }

  CurateTelemetryHandler(EventCurator curator) {
    this.curator = curator;
  }

  @Override
  public List<String> handleRequest(Map<String, Object> event, Context context) {
    return new DayWindowRequest(event).curatedBy(curator);
  }
}
