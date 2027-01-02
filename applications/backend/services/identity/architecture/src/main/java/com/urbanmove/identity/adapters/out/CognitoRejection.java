package com.urbanmove.identity.adapters.out;

import com.urbanmove.shared.domain.model.RejectedRequestException;
import com.urbanmove.shared.domain.model.RejectionReason;

enum CognitoRejection {
  ACCOUNT_EXISTS(RejectionReason.CONFLICT, "The email is registered"),
  ACCOUNT_NOT_CONFIRMED(RejectionReason.UNAUTHENTICATED, "Confirm your email"),
  INVALID_CODE(RejectionReason.INVALID_INPUT, "Wrong or expired code"),
  INVALID_INPUT(RejectionReason.INVALID_INPUT, "A field is not valid"),
  INVALID_MFA_CODE(RejectionReason.UNAUTHENTICATED, "Wrong or expired code"),
  LOGIN_REJECTED(RejectionReason.UNAUTHENTICATED, "Log in again"),
  TOO_MANY_ATTEMPTS(RejectionReason.TOO_MANY_REQUESTS, "Wait before trying again"),
  USER_NOT_FOUND(RejectionReason.NOT_FOUND, "There is no such user"),
  WEAK_PASSWORD(
      RejectionReason.INVALID_INPUT, "Use a longer password with lowercase, uppercase and numbers");

  private final RejectionReason reason;
  private final String message;

  CognitoRejection(RejectionReason reason, String message) {
    this.reason = reason;
    this.message = message;
  }

  RejectedRequestException toException() {
    return new RejectedRequestException(reason, name(), message);
  }
}
