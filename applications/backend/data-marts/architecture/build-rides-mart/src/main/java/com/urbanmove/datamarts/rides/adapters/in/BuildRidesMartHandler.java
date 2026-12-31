package com.urbanmove.datamarts.rides.adapters.in;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.urbanmove.datamarts.rides.configuration.RideMartFactory;
import com.urbanmove.datamarts.shared.adapters.in.ChangedDaysRequest;
import com.urbanmove.datamarts.shared.ports.in.MartBuilder;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class BuildRidesMartHandler implements RequestHandler<Map<String, Object>, List<String>> {

  private final MartBuilder mart;

  public BuildRidesMartHandler() {
    this(RideMartFactory.fromEnvironment().builder());
  }

  BuildRidesMartHandler(MartBuilder mart) {
    this.mart = mart;
  }

  @Override
  public List<String> handleRequest(Map<String, Object> event, Context context) {
    List<LocalDate> days = new ChangedDaysRequest(event).days();
    mart.build(days);
    return days.stream().map(LocalDate::toString).toList();
  }
}
