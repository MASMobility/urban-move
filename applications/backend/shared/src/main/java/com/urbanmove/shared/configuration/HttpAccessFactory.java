package com.urbanmove.shared.configuration;

import com.urbanmove.shared.adapters.in.HttpAccess;
import com.urbanmove.shared.adapters.out.LambdaActivityLog;
import java.util.List;
import java.util.Optional;

public final class HttpAccessFactory {

  private HttpAccessFactory() {}

  public static HttpAccess open() {
    return new HttpAccess(Optional.empty(), new LambdaActivityLog());
  }

  public static HttpAccess restricted() {
    return restricted(LambdaConfiguration.fromEnvironment());
  }

  static HttpAccess restricted(LambdaConfiguration configuration) {
    List<String> roles = List.of(configuration.required("ALLOWED_ROLES").split(","));
    return new HttpAccess(Optional.of(roles), new LambdaActivityLog());
  }
}
