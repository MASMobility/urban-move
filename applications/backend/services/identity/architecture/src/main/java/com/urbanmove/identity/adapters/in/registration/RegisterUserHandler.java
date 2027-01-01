package com.urbanmove.identity.adapters.in.registration;

import com.urbanmove.identity.configuration.IdentityFactory;
import com.urbanmove.identity.domain.model.AccountRequest;
import com.urbanmove.identity.ports.out.AccountRegistry;
import com.urbanmove.shared.adapters.in.HttpAccess;
import com.urbanmove.shared.adapters.in.HttpAnswer;
import com.urbanmove.shared.adapters.in.HttpEndpoint;
import com.urbanmove.shared.adapters.in.HttpRequest;
import com.urbanmove.shared.configuration.HttpAccessFactory;
import java.util.Map;

public final class RegisterUserHandler extends HttpEndpoint {

  private final AccountRegistry accounts;

  public RegisterUserHandler() {
    this(IdentityFactory.fromEnvironment().accounts(), HttpAccessFactory.open());
  }

  public RegisterUserHandler(AccountRegistry accounts, HttpAccess access) {
    super(access);
    this.accounts = accounts;
  }

  @Override
  protected HttpAnswer answer(HttpRequest request) {
    String userId = accounts.register(accountIn(request));
    return HttpAnswer.created(Map.of("userId", userId));
  }

  private static AccountRequest accountIn(HttpRequest request) {
    return new AccountRequest(
        request.text("email"),
        request.text("password"),
        request.text("name"),
        request.optionalText("phone"));
  }
}
