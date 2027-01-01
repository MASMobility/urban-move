package com.urbanmove.identity.ports.out;

import com.urbanmove.identity.domain.model.Role;
import java.util.Set;

public interface UserDirectory {

  String emailOf(String userId);

  Set<Role> rolesOf(String userId);

  void addRole(String userId, Role role);

  void removeRole(String userId, Role role);

  void setPassword(String userId, String password);

  void disable(String userId);

  void closeSessions(String userId);
}
