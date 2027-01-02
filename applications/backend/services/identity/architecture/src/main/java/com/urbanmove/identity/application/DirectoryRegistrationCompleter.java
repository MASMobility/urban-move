package com.urbanmove.identity.application;

import com.urbanmove.identity.domain.model.RegisteredUser;
import com.urbanmove.identity.domain.model.Role;
import com.urbanmove.identity.domain.rules.FirstRoleRule;
import com.urbanmove.identity.ports.in.RegistrationCompleter;
import com.urbanmove.identity.ports.out.RegistrationAnnouncer;
import com.urbanmove.identity.ports.out.UserDirectory;
import java.time.Clock;

public record DirectoryRegistrationCompleter(
    UserDirectory users, RegistrationAnnouncer announcer, FirstRoleRule rule, Clock clock)
    implements RegistrationCompleter {

  @Override
  public void complete(String userId) {
    Role role = rule.roleOf(users.emailOf(userId));
    users.addRole(userId, role);
    announcer.announce(new RegisteredUser(userId, role, clock.instant()));
  }
}
