package com.urbanmove.shared.adapters.in;

import com.urbanmove.shared.domain.model.RejectedRequestException;
import com.urbanmove.shared.domain.model.RejectionReason;
import com.urbanmove.shared.ports.out.ActivityLog;
import java.util.List;
import java.util.Optional;

public record HttpAccess(Optional<List<String>> allowedRoles, ActivityLog log) {

  void check(HttpRequest request) {
    if (!allowedRoles.map(roles -> isAnyIn(request.roles(), roles)).orElse(true)) {
      throw new RejectedRequestException(
          RejectionReason.FORBIDDEN, "ROLE_NOT_ALLOWED", "Your role cannot do this");
    }
  }

  private static boolean isAnyIn(List<String> roles, List<String> allowed) {
    return roles.stream().anyMatch(allowed::contains);
  }
}
