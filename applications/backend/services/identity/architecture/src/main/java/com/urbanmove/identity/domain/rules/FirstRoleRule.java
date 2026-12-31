package com.urbanmove.identity.domain.rules;

import com.urbanmove.identity.domain.model.Role;
import java.util.Optional;

public record FirstRoleRule(Optional<String> adminEmail) {

  public Role roleOf(String email) {
    return adminEmail.filter(email::equalsIgnoreCase).map(admin -> Role.ADMIN).orElse(Role.USERS);
  }

  @Override
  public String toString() {
    return "Rule of the first role";
  }
}
