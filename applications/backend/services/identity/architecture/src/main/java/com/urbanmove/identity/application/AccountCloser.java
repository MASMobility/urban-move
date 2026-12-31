package com.urbanmove.identity.application;

import com.urbanmove.identity.ports.out.UserDirectory;

public record AccountCloser(UserDirectory users) {

  public void close(String userId) {
    users.disable(userId);
    users.closeSessions(userId);
  }
}
