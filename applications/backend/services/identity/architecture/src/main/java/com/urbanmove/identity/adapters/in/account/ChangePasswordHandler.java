package com.urbanmove.identity.adapters.in.account;

import com.urbanmove.identity.configuration.IdentityFactory;
import com.urbanmove.identity.domain.model.PasswordChange;
import com.urbanmove.identity.ports.in.PasswordChanger;
import com.urbanmove.shared.adapters.in.HttpAccess;
import com.urbanmove.shared.adapters.in.HttpAnswer;
import com.urbanmove.shared.adapters.in.HttpEndpoint;
import com.urbanmove.shared.adapters.in.HttpRequest;
import com.urbanmove.shared.configuration.HttpAccessFactory;

public final class ChangePasswordHandler extends HttpEndpoint {

  private final PasswordChanger passwords;

  public ChangePasswordHandler() {
    this(IdentityFactory.fromEnvironment().passwordChanger(), HttpAccessFactory.restricted());
  }

  public ChangePasswordHandler(PasswordChanger passwords, HttpAccess access) {
    super(access);
    this.passwords = passwords;
  }

  @Override
  protected HttpAnswer answer(HttpRequest request) {
    passwords.change(
        new PasswordChange(
            request.userId(), request.text("currentPassword"), request.text("newPassword")));
    return HttpAnswer.empty();
  }
}
