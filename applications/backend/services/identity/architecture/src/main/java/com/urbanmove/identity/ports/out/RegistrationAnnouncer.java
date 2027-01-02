package com.urbanmove.identity.ports.out;

import com.urbanmove.identity.domain.model.RegisteredUser;

public interface RegistrationAnnouncer {

  void announce(RegisteredUser user);
}
