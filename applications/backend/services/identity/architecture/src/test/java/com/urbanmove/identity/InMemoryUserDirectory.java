package com.urbanmove.identity;

import com.urbanmove.identity.domain.model.Role;
import com.urbanmove.identity.ports.out.UserDirectory;
import com.urbanmove.shared.domain.model.RejectedRequestException;
import com.urbanmove.shared.domain.model.RejectionReason;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class InMemoryUserDirectory implements UserDirectory {

  public final Map<String, Set<Role>> roles = new HashMap<>();
  public final Map<String, String> passwords = new HashMap<>();
  public final Set<String> disabled = new HashSet<>();
  public final Set<String> signedOut = new HashSet<>();

  public InMemoryUserDirectory with(String userId, Role... current) {
    Set<Role> assigned = EnumSet.noneOf(Role.class);
    assigned.addAll(Set.of(current));
    roles.put(userId, assigned);
    return this;
  }

  @Override
  public String emailOf(String userId) {
    rolesOf(userId);
    return userId + "@example.com";
  }

  @Override
  public Set<Role> rolesOf(String userId) {
    return Set.copyOf(existing(userId));
  }

  @Override
  public void addRole(String userId, Role role) {
    existing(userId).add(role);
  }

  @Override
  public void removeRole(String userId, Role role) {
    existing(userId).remove(role);
  }

  @Override
  public void setPassword(String userId, String password) {
    existing(userId);
    passwords.put(userId, password);
  }

  @Override
  public void disable(String userId) {
    existing(userId);
    disabled.add(userId);
  }

  @Override
  public void closeSessions(String userId) {
    existing(userId);
    signedOut.add(userId);
  }

  private Set<Role> existing(String userId) {
    return Optional.ofNullable(roles.get(userId))
        .orElseThrow(
            () ->
                new RejectedRequestException(
                    RejectionReason.NOT_FOUND, "USER_NOT_FOUND", "There is no such user"));
  }
}
