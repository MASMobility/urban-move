package com.urbanmove.identity.adapters.in.registration;

import com.urbanmove.identity.configuration.IdentityFactory;
import com.urbanmove.identity.ports.out.AccountRegistry;
import com.urbanmove.shared.adapters.in.HttpAccess;
import com.urbanmove.shared.adapters.in.HttpAnswer;
import com.urbanmove.shared.adapters.in.HttpEndpoint;
import com.urbanmove.shared.adapters.in.HttpRequest;
import com.urbanmove.shared.configuration.HttpAccessFactory;

public final class ResendConfirmationCodeHandler extends HttpEndpoint {

  private final AccountRegistry accounts;

  public ResendConfirmationCodeHandler() {
    this(IdentityFactory.fromEnvironment().accounts(), HttpAccessFactory.open());
  }

  public ResendConfirmationCodeHandler(AccountRegistry accounts, HttpAccess access) {
    super(access);
    this.accounts = accounts;
  }

  @Override
  protected HttpAnswer answer(HttpRequest request) {
    accounts.resendCode(request.text("email"));
    return HttpAnswer.empty();
  }
}
