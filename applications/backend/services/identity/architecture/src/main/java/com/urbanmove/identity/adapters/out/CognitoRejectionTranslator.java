package com.urbanmove.identity.adapters.out;

import com.urbanmove.shared.domain.model.RejectedRequestException;
import com.urbanmove.shared.domain.model.RejectionReason;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import software.amazon.awssdk.services.cognitoidentityprovider.model.CodeMismatchException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.CognitoIdentityProviderException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.EnableSoftwareTokenMfaException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.ExpiredCodeException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.InvalidParameterException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.InvalidPasswordException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.LimitExceededException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.NotAuthorizedException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.PasswordResetRequiredException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.TooManyFailedAttemptsException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.TooManyRequestsException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.UserNotConfirmedException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.UserNotFoundException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.UsernameExistsException;

record CognitoRejectionTranslator(Map<Class<?>, Rejection> rejections) {

  private static final Rejection BAD_LOGIN =
      new Rejection(RejectionReason.UNAUTHENTICATED, "LOGIN_REJECTED", "Log in again");
  private static final Rejection BAD_MFA_CODE =
      new Rejection(RejectionReason.UNAUTHENTICATED, "INVALID_MFA_CODE", "Wrong or expired code");
  private static final Rejection BAD_EMAIL_CODE =
      new Rejection(RejectionReason.INVALID_INPUT, "INVALID_CODE", "Wrong or expired code");
  private static final Rejection BAD_INPUT =
      new Rejection(RejectionReason.INVALID_INPUT, "INVALID_INPUT", "A field is not valid");
  private static final Rejection WEAK_PASSWORD =
      new Rejection(
          RejectionReason.INVALID_INPUT,
          "WEAK_PASSWORD",
          "Use a longer password with lowercase, uppercase and numbers");
  private static final Rejection WAIT =
      new Rejection(
          RejectionReason.TOO_MANY_REQUESTS, "TOO_MANY_ATTEMPTS", "Wait before trying again");

  static CognitoRejectionTranslator ofAccounts() {
    return new CognitoRejectionTranslator(
        Map.of(
            UsernameExistsException.class,
            new Rejection(RejectionReason.CONFLICT, "ACCOUNT_EXISTS", "The email is registered"),
            InvalidPasswordException.class, WEAK_PASSWORD,
            CodeMismatchException.class, BAD_EMAIL_CODE,
            ExpiredCodeException.class, BAD_EMAIL_CODE,
            NotAuthorizedException.class, BAD_EMAIL_CODE,
            UserNotFoundException.class, BAD_EMAIL_CODE,
            InvalidParameterException.class, BAD_INPUT,
            LimitExceededException.class, WAIT,
            TooManyFailedAttemptsException.class, WAIT,
            TooManyRequestsException.class, WAIT));
  }

  static CognitoRejectionTranslator ofSessions() {
    return new CognitoRejectionTranslator(
        Map.of(
            NotAuthorizedException.class, BAD_LOGIN,
            UserNotFoundException.class, BAD_LOGIN,
            PasswordResetRequiredException.class, BAD_LOGIN,
            UserNotConfirmedException.class,
            new Rejection(
                RejectionReason.UNAUTHENTICATED, "ACCOUNT_NOT_CONFIRMED", "Confirm your email"),
            CodeMismatchException.class, BAD_MFA_CODE,
            ExpiredCodeException.class, BAD_MFA_CODE,
            EnableSoftwareTokenMfaException.class, BAD_MFA_CODE,
            InvalidParameterException.class, BAD_INPUT,
            TooManyFailedAttemptsException.class, WAIT,
            TooManyRequestsException.class, WAIT));
  }

  static CognitoRejectionTranslator ofUsers() {
    return new CognitoRejectionTranslator(
        Map.of(
            UserNotFoundException.class,
            new Rejection(RejectionReason.NOT_FOUND, "USER_NOT_FOUND", "There is no such user"),
            InvalidPasswordException.class, WEAK_PASSWORD));
  }

  <T> T call(Supplier<T> request) {
    try {
      return request.get();
    } catch (CognitoIdentityProviderException e) {
      throw translate(e);
    }
  }

  private RuntimeException translate(CognitoIdentityProviderException failure) {
    return Optional.ofNullable(rejections.get(failure.getClass()))
        .<RuntimeException>map(Rejection::toException)
        .orElse(failure);
  }

  record Rejection(RejectionReason reason, String code, String message) {

    RejectedRequestException toException() {
      return new RejectedRequestException(reason, code, message);
    }
  }
}
