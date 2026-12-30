package com.urbanmove.shared.adapters.out;

import java.time.Duration;

public final class ThreadPause {

  private ThreadPause() {}

  public static void hold(Duration duration) {
    try {
      Thread.sleep(duration);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("Interrupted while waiting for AWS", e);
    }
  }
}
