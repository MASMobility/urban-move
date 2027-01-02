package com.urbanmove.identity.adapters.out;

import com.urbanmove.identity.domain.model.SessionTokens;
import java.util.Optional;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AuthenticationResultType;

final class CognitoTokenReader {

  private CognitoTokenReader() {}

  static SessionTokens read(AuthenticationResultType result) {
    return new SessionTokens(
        result.accessToken(),
        result.idToken(),
        Optional.ofNullable(result.refreshToken()),
        result.expiresIn());
  }
}
