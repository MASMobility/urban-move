package com.urbanmove.identity.adapters.in.account;

import com.urbanmove.identity.configuration.IdentityFactory;
import com.urbanmove.identity.domain.model.Role;
import com.urbanmove.identity.ports.in.RoleAssigner;
import com.urbanmove.shared.adapters.in.HttpAccess;
import com.urbanmove.shared.adapters.in.HttpAnswer;
import com.urbanmove.shared.adapters.in.HttpEndpoint;
import com.urbanmove.shared.adapters.in.HttpRequest;
import com.urbanmove.shared.configuration.HttpAccessFactory;
import com.urbanmove.shared.domain.model.RejectedRequestException;
import com.urbanmove.shared.domain.model.RejectionReason;

public final class SetUserRoleHandler extends HttpEndpoint {

  private final RoleAssigner roles;

  public SetUserRoleHandler() {
    this(IdentityFactory.fromEnvironment().roleAssigner(), HttpAccessFactory.restricted());
  }

  public SetUserRoleHandler(RoleAssigner roles, HttpAccess access) {
    super(access);
    this.roles = roles;
  }

  @Override
  protected HttpAnswer answer(HttpRequest request) {
    roles.assign(request.pathParameter("userId"), roleIn(request));
    return HttpAnswer.empty();
  }

  private static Role roleIn(HttpRequest request) {
    return Role.named(request.text("role")).orElseThrow(SetUserRoleHandler::unknownRole);
  }

  private static RejectedRequestException unknownRole() {
    return new RejectedRequestException(
        RejectionReason.INVALID_INPUT, "UNKNOWN_ROLE", "The role must be users or staff");
  }
}
