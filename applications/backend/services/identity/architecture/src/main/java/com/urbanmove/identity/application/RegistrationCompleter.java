package com.urbanmove.identity.application;

import com.urbanmove.identity.domain.model.RegisteredUser;
import com.urbanmove.identity.domain.model.Role;
import com.urbanmove.identity.ports.out.RegistrationAnnouncer;
import com.urbanmove.identity.ports.out.UserDirectory;
import java.time.Clock;

public record RegistrationCompleter(
    UserDirectory users, RegistrationAnnouncer announcer, Clock clock) {

  public void complete(String userId) {
    users.addRole(userId, Role.USERS);
    announcer.announce(new RegisteredUser(userId, Role.USERS, clock.instant()));
  }
}
