package com.urbanmove.identity.adapters.in;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import com.urbanmove.identity.domain.model.SessionTokens;

@JsonInclude(Include.NON_NULL)
record TokensBody(String accessToken, String idToken, String refreshToken, int expiresIn) {

  static TokensBody of(SessionTokens tokens) {
    String refreshToken = tokens.refreshToken().orElse(null);
    return new TokensBody(
        tokens.accessToken(), tokens.idToken(), refreshToken, tokens.expiresIn());
  }
}
