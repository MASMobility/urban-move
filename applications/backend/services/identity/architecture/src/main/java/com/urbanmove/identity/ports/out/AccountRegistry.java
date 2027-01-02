package com.urbanmove.identity.ports.out;

import com.urbanmove.identity.domain.model.AccountRequest;

public interface AccountRegistry {

  String register(AccountRequest request);

  void confirm(String email, String code);

  void resendCode(String email);
}
