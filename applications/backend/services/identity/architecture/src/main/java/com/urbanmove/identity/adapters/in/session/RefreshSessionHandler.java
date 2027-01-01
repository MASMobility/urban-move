package com.urbanmove.identity.adapters.in.session;

import com.urbanmove.identity.adapters.in.TokensBody;
import com.urbanmove.identity.configuration.IdentityFactory;
import com.urbanmove.identity.ports.out.SessionProvider;
import com.urbanmove.shared.adapters.in.HttpAccess;
import com.urbanmove.shared.adapters.in.HttpAnswer;
import com.urbanmove.shared.adapters.in.HttpEndpoint;
import com.urbanmove.shared.adapters.in.HttpRequest;
import com.urbanmove.shared.configuration.HttpAccessFactory;

public final class RefreshSessionHandler extends HttpEndpoint {

  private final SessionProvider sessions;

  public RefreshSessionHandler() {
    this(IdentityFactory.fromEnvironment().sessions(), HttpAccessFactory.open());
  }

  public RefreshSessionHandler(SessionProvider sessions, HttpAccess access) {
    super(access);
    this.sessions = sessions;
  }

  @Override
  protected HttpAnswer answer(HttpRequest request) {
    return HttpAnswer.ok(TokensBody.of(sessions.refresh(request.text("refreshToken"))));
  }
}
