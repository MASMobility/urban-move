package com.urbanmove.identity.adapters.in.mfa;

import com.urbanmove.identity.domain.model.MfaAnswer;
import com.urbanmove.shared.adapters.in.HttpRequest;

final class MfaAnswerParser {

  private MfaAnswerParser() {}

  static MfaAnswer parse(HttpRequest request) {
    return new MfaAnswer(request.text("email"), request.text("session"), request.text("code"));
  }
}
