package com.urbanmove.identity.application;

import com.urbanmove.identity.domain.model.Role;
import com.urbanmove.identity.ports.in.RoleAssigner;
import com.urbanmove.identity.ports.out.UserDirectory;
import com.urbanmove.shared.domain.model.RejectedRequestException;
import com.urbanmove.shared.domain.model.RejectionReason;
import java.util.Set;
import java.util.function.Predicate;

public record DirectoryRoleAssigner(UserDirectory users) implements RoleAssigner {

  @Override
  public void assign(String userId, Role role) {
    Set<Role> current = users.rolesOf(userId);
    protectAdmins(current, role);
    users.addRole(userId, role);
    current.stream()
        .filter(Predicate.not(role::equals))
        .forEach(old -> users.removeRole(userId, old));
  }

  private static void protectAdmins(Set<Role> current, Role role) {
    if (current.contains(Role.ADMIN) || !role.canBeAssigned()) {
      throw new RejectedRequestException(
          RejectionReason.FORBIDDEN, "ADMIN_IS_PROTECTED", "The role of an admin cannot be given or taken away");
    }
  }
}
