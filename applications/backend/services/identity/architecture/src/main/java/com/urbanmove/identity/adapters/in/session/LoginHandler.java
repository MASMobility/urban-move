package com.urbanmove.identity.adapters.in.session;

import com.urbanmove.identity.configuration.IdentityFactory;
import com.urbanmove.identity.domain.model.LoginCredentials;
import com.urbanmove.identity.ports.out.SessionProvider;
import com.urbanmove.shared.adapters.in.HttpAccess;
import com.urbanmove.shared.adapters.in.HttpAnswer;
import com.urbanmove.shared.adapters.in.HttpEndpoint;
import com.urbanmove.shared.adapters.in.HttpRequest;
import com.urbanmove.shared.configuration.HttpAccessFactory;

public final class LoginHandler extends HttpEndpoint {

  private final SessionProvider sessions;

  public LoginHandler() {
    this(IdentityFactory.fromEnvironment().sessions(), HttpAccessFactory.open());
  }

  public LoginHandler(SessionProvider sessions, HttpAccess access) {
    super(access);
    this.sessions = sessions;
  }

  @Override
  protected HttpAnswer answer(HttpRequest request) {
    LoginCredentials credentials =
        new LoginCredentials(request.text("email"), request.text("password"));
    return HttpAnswer.ok(sessions.login(credentials));
  }
}
