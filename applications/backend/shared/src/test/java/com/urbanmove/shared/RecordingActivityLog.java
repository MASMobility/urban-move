package com.urbanmove.shared;

import com.urbanmove.shared.ports.out.ActivityLog;
import java.util.ArrayList;
import java.util.List;

public final class RecordingActivityLog implements ActivityLog {

  public final List<String> warnings = new ArrayList<>();
  public final List<String> errors = new ArrayList<>();

  @Override
  public void info(String message) {}

  @Override
  public void warn(String message) {
    warnings.add(message);
  }

  @Override
  public void error(String message) {
    errors.add(message);
  }
}
