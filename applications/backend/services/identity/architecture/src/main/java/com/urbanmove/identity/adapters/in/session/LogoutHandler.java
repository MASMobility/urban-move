package com.urbanmove.identity.adapters.in.session;

import com.urbanmove.identity.configuration.IdentityFactory;
import com.urbanmove.identity.ports.out.UserDirectory;
import com.urbanmove.shared.adapters.in.HttpAccess;
import com.urbanmove.shared.adapters.in.HttpAnswer;
import com.urbanmove.shared.adapters.in.HttpEndpoint;
import com.urbanmove.shared.adapters.in.HttpRequest;
import com.urbanmove.shared.configuration.HttpAccessFactory;

public final class LogoutHandler extends HttpEndpoint {

  private final UserDirectory users;

  public LogoutHandler() {
    this(IdentityFactory.fromEnvironment().users(), HttpAccessFactory.restricted());
  }

  public LogoutHandler(UserDirectory users, HttpAccess access) {
    super(access);
    this.users = users;
  }

  @Override
  protected HttpAnswer answer(HttpRequest request) {
    users.closeSessions(request.userId());
    return HttpAnswer.empty();
  }
}
