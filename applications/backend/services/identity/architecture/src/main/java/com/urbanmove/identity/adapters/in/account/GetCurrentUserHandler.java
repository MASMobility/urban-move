package com.urbanmove.identity.adapters.in.account;

import com.urbanmove.identity.configuration.IdentityFactory;
import com.urbanmove.identity.ports.out.UserDirectory;
import com.urbanmove.shared.adapters.in.HttpAccess;
import com.urbanmove.shared.adapters.in.HttpAnswer;
import com.urbanmove.shared.adapters.in.HttpEndpoint;
import com.urbanmove.shared.adapters.in.HttpRequest;
import com.urbanmove.shared.configuration.HttpAccessFactory;

public final class GetCurrentUserHandler extends HttpEndpoint {

  private final UserDirectory users;

  public GetCurrentUserHandler() {
    this(IdentityFactory.fromEnvironment().users(), HttpAccessFactory.restricted());
  }

  public GetCurrentUserHandler(UserDirectory users, HttpAccess access) {
    super(access);
    this.users = users;
  }

  @Override
  protected HttpAnswer answer(HttpRequest request) {
    String userId = request.userId();
    return HttpAnswer.ok(new CurrentUserBody(userId, users.emailOf(userId), request.roles()));
  }
}
