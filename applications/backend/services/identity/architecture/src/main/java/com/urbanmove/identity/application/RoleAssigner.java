package com.urbanmove.identity.application;

import com.urbanmove.identity.domain.model.Role;
import com.urbanmove.identity.ports.out.UserDirectory;
import java.util.function.Predicate;

public record RoleAssigner(UserDirectory users) {

  public void assign(String userId, Role role) {
    users.addRole(userId, role);
    users.rolesOf(userId).stream()
        .filter(Predicate.not(role::equals))
        .forEach(old -> users.removeRole(userId, old));
  }
}
