package com.urbanmove.shared.configuration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class HttpAccessFactoryTest {

  @Test
  void theRolesComeFromTheRegistry() {
    LambdaConfiguration configuration =
        new LambdaConfiguration(Map.of("ALLOWED_ROLES", "staff,admin"));

    assertEquals(
        List.of("staff", "admin"),
        HttpAccessFactory.restricted(configuration).allowedRoles().orElseThrow());
  }

  @Test
  void aRestrictedRouteWithoutRolesDoesNotStart() {
    LambdaConfiguration empty = new LambdaConfiguration(Map.of());

    assertThrows(IllegalStateException.class, () -> HttpAccessFactory.restricted(empty));
  }
}
