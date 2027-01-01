package com.urbanmove.identity.adapters.in.mfa;

import com.urbanmove.identity.adapters.in.TokensBody;
import com.urbanmove.identity.configuration.IdentityFactory;
import com.urbanmove.identity.ports.out.MfaEnroller;
import com.urbanmove.shared.adapters.in.HttpAccess;
import com.urbanmove.shared.adapters.in.HttpAnswer;
import com.urbanmove.shared.adapters.in.HttpEndpoint;
import com.urbanmove.shared.adapters.in.HttpRequest;
import com.urbanmove.shared.configuration.HttpAccessFactory;

public final class VerifyMfaSetupHandler extends HttpEndpoint {

  private final MfaEnroller mfa;

  public VerifyMfaSetupHandler() {
    this(IdentityFactory.fromEnvironment().mfa(), HttpAccessFactory.open());
  }

  public VerifyMfaSetupHandler(MfaEnroller mfa, HttpAccess access) {
    super(access);
    this.mfa = mfa;
  }

  @Override
  protected HttpAnswer answer(HttpRequest request) {
    return HttpAnswer.ok(TokensBody.of(mfa.verify(MfaAnswerParser.parse(request))));
  }
}
