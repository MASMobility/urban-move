package com.urbanmove.shared.ports.out;

public interface ActivityLog {

  void info(String message);

  void warn(String message);

  void error(String message);
}
