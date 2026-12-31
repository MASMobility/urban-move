package com.urbanmove.identity.ports.out;

import com.urbanmove.identity.domain.model.MfaAnswer;
import com.urbanmove.identity.domain.model.MfaEnrolment;
import com.urbanmove.identity.domain.model.SessionTokens;

public interface MfaEnroller {

  MfaEnrolment start(String session);

  SessionTokens verify(MfaAnswer answer);
}
