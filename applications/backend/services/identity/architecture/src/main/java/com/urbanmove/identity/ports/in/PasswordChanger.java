package com.urbanmove.identity.ports.in;

import com.urbanmove.identity.domain.model.PasswordChange;

public interface PasswordChanger {

  void change(PasswordChange request);
}
