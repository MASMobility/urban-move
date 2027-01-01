package com.urbanmove.identity.ports.in;

import com.urbanmove.identity.domain.model.Role;

public interface RoleAssigner {

  void assign(String userId, Role role);
}
