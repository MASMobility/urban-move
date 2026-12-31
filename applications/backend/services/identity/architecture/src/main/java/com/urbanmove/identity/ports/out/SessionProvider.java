package com.urbanmove.identity.ports.out;

import com.urbanmove.identity.domain.model.LoginChallenge;
import com.urbanmove.identity.domain.model.LoginCredentials;
import com.urbanmove.identity.domain.model.MfaAnswer;
import com.urbanmove.identity.domain.model.SessionTokens;

public interface SessionProvider {

  LoginChallenge login(LoginCredentials credentials);

  SessionTokens completeLogin(MfaAnswer answer);

  SessionTokens refresh(String refreshToken);
}
