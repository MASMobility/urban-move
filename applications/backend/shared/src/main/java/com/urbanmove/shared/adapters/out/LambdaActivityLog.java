package com.urbanmove.shared.adapters.out;

import com.amazonaws.services.lambda.runtime.LambdaRuntime;
import com.amazonaws.services.lambda.runtime.logging.LogLevel;
import com.urbanmove.shared.ports.out.ActivityLog;

public final class LambdaActivityLog implements ActivityLog {

  @Override
  public void info(String message) {
    LambdaRuntime.getLogger().log(message, LogLevel.INFO);
  }

  @Override
  public void warn(String message) {
    LambdaRuntime.getLogger().log(message, LogLevel.WARN);
  }

  @Override
  public void error(String message) {
    LambdaRuntime.getLogger().log(message, LogLevel.ERROR);
  }
}
