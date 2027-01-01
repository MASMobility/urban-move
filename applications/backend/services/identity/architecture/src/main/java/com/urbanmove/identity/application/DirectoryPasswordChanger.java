package com.urbanmove.identity.application;

import com.urbanmove.identity.domain.model.LoginCredentials;
import com.urbanmove.identity.domain.model.PasswordChange;
import com.urbanmove.identity.ports.in.PasswordChanger;
import com.urbanmove.identity.ports.out.SessionProvider;
import com.urbanmove.identity.ports.out.UserDirectory;

public record DirectoryPasswordChanger(UserDirectory users, SessionProvider sessions)
    implements PasswordChanger {

  @Override
  public void change(PasswordChange request) {
    checkCurrentPassword(request);
    users.setPassword(request.userId(), request.newPassword());
    users.closeSessions(request.userId());
  }

  private void checkCurrentPassword(PasswordChange request) {
    sessions.login(
        new LoginCredentials(users.emailOf(request.userId()), request.currentPassword()));
  }
}
