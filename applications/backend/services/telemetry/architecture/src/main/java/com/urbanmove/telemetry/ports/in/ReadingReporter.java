package com.urbanmove.telemetry.ports.in;

import com.urbanmove.telemetry.domain.model.Reading;
import java.util.List;

public interface ReadingReporter {

  void report(List<Reading> readings);
}
