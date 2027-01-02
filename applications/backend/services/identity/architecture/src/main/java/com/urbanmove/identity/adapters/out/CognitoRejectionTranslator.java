package com.urbanmove.identity.adapters.out;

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

record CognitoRejectionTranslator(Map<Class<?>, CognitoRejection> rejections) {

  static CognitoRejectionTranslator ofAccounts() {
    return new CognitoRejectionTranslator(
        Map.of(
            UsernameExistsException.class, CognitoRejection.ACCOUNT_EXISTS,
            InvalidPasswordException.class, CognitoRejection.WEAK_PASSWORD,
            CodeMismatchException.class, CognitoRejection.INVALID_CODE,
            ExpiredCodeException.class, CognitoRejection.INVALID_CODE,
            NotAuthorizedException.class, CognitoRejection.INVALID_CODE,
            UserNotFoundException.class, CognitoRejection.INVALID_CODE,
            InvalidParameterException.class, CognitoRejection.INVALID_INPUT,
            LimitExceededException.class, CognitoRejection.TOO_MANY_ATTEMPTS,
            TooManyFailedAttemptsException.class, CognitoRejection.TOO_MANY_ATTEMPTS,
            TooManyRequestsException.class, CognitoRejection.TOO_MANY_ATTEMPTS));
  }

  static CognitoRejectionTranslator ofSessions() {
    return new CognitoRejectionTranslator(
        Map.of(
            NotAuthorizedException.class, CognitoRejection.LOGIN_REJECTED,
            UserNotFoundException.class, CognitoRejection.LOGIN_REJECTED,
            PasswordResetRequiredException.class, CognitoRejection.LOGIN_REJECTED,
            UserNotConfirmedException.class, CognitoRejection.ACCOUNT_NOT_CONFIRMED,
            CodeMismatchException.class, CognitoRejection.INVALID_MFA_CODE,
            ExpiredCodeException.class, CognitoRejection.INVALID_MFA_CODE,
            EnableSoftwareTokenMfaException.class, CognitoRejection.INVALID_MFA_CODE,
            InvalidParameterException.class, CognitoRejection.INVALID_INPUT,
            TooManyFailedAttemptsException.class, CognitoRejection.TOO_MANY_ATTEMPTS,
            TooManyRequestsException.class, CognitoRejection.TOO_MANY_ATTEMPTS));
  }

  static CognitoRejectionTranslator ofUsers() {
    return new CognitoRejectionTranslator(
        Map.of(
            UserNotFoundException.class, CognitoRejection.USER_NOT_FOUND,
            InvalidPasswordException.class, CognitoRejection.WEAK_PASSWORD));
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
        .<RuntimeException>map(CognitoRejection::toException)
        .orElse(failure);
  }
}
