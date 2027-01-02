package com.urbanmove.identity.application;

import com.urbanmove.identity.ports.in.AccountCloser;
import com.urbanmove.identity.ports.out.UserDirectory;

public record DirectoryAccountCloser(UserDirectory users) implements AccountCloser {

  @Override
  public void close(String userId) {
    users.disable(userId);
    users.closeSessions(userId);
  }
}
