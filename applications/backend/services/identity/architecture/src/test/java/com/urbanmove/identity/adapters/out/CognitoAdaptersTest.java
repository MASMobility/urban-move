package com.urbanmove.identity.adapters.out;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.urbanmove.identity.domain.model.AccountRequest;
import com.urbanmove.identity.domain.model.LoginChallenge;
import com.urbanmove.identity.domain.model.LoginCredentials;
import com.urbanmove.identity.domain.model.LoginStep;
import com.urbanmove.identity.domain.model.MfaAnswer;
import com.urbanmove.identity.domain.model.MfaEnrolment;
import com.urbanmove.identity.domain.model.PasswordChange;
import com.urbanmove.identity.domain.model.Role;
import com.urbanmove.identity.domain.model.SessionTokens;
import com.urbanmove.shared.domain.model.RejectedRequestException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminInitiateAuthResponse;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminListGroupsForUserResponse;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminRespondToAuthChallengeResponse;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminSetUserPasswordResponse;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AssociateSoftwareTokenResponse;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AuthenticationResultType;
import software.amazon.awssdk.services.cognitoidentityprovider.model.ChallengeNameType;
import software.amazon.awssdk.services.cognitoidentityprovider.model.CodeMismatchException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.GroupType;
import software.amazon.awssdk.services.cognitoidentityprovider.model.InternalErrorException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.InvalidPasswordException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.LimitExceededException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.NotAuthorizedException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.ResendConfirmationCodeResponse;
import software.amazon.awssdk.services.cognitoidentityprovider.model.SignUpResponse;
import software.amazon.awssdk.services.cognitoidentityprovider.model.UserNotFoundException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.UsernameExistsException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.VerifySoftwareTokenResponse;

class CognitoAdaptersTest {

  private static final AuthenticationResultType TOKENS =
      AuthenticationResultType.builder()
          .accessToken("access")
          .idToken("id")
          .refreshToken("refresh")
          .expiresIn(900)
          .build();
  private static final MfaAnswer ANSWER = new MfaAnswer("ana@example.com", "session-1", "123456");

  @Test
  void aNewAccountKeepsItsDataInCognito() {
    FakeCognito cognito = answering("signUp", SignUpResponse.builder().userSub("user-1").build());

    assertEquals("user-1", registryOf(cognito).register(account(Optional.of("+34600000000"))));
    String attributes = cognito.sent(0, "UserAttributes");
    assertTrue(attributes.contains("phone_number") && attributes.contains("name"));
    assertEquals("client", cognito.sent(0, "ClientId"));
  }

  @Test
  void anAccountWithoutPhoneDoesNotSendIt() {
    FakeCognito cognito = answering("signUp", SignUpResponse.builder().userSub("user-1").build());

    registryOf(cognito).register(account(Optional.empty()));

    assertFalse(cognito.sent(0, "UserAttributes").contains("phone_number"));
  }

  @Test
  void anEmailCannotBeRegisteredTwice() {
    CognitoAccountRegistry registry =
        registryOf(answering("signUp", UsernameExistsException.builder().build()));

    assertRejected("ACCOUNT_EXISTS", () -> registry.register(account(Optional.empty())));
  }

  @Test
  void aWrongEmailCodeAndAnUnknownEmailLookTheSame() {
    for (Object failure :
        Set.of(CodeMismatchException.builder().build(), UserNotFoundException.builder().build())) {
      CognitoAccountRegistry registry = registryOf(answering("confirmSignUp", failure));

      assertRejected("INVALID_CODE", () -> registry.confirm("ana@example.com", "000000"));
    }
  }

  @Test
  void anotherCodeIsSentToTheSameEmail() {
    FakeCognito cognito =
        answering("resendConfirmationCode", ResendConfirmationCodeResponse.builder().build());

    registryOf(cognito).resendCode("ana@example.com");

    assertEquals("ana@example.com", cognito.sent(0, "Username"));
    assertEquals("client", cognito.sent(0, "ClientId"));
  }

  @Test
  void askingForTooManyCodesMeansWaiting() {
    CognitoAccountRegistry registry =
        registryOf(answering("resendConfirmationCode", LimitExceededException.builder().build()));

    assertRejected("TOO_MANY_ATTEMPTS", () -> registry.resendCode("ana@example.com"));
  }

  @Test
  void aCorrectPasswordOnlyGivesTheMfaChallenge() {
    FakeCognito cognito = answering("adminInitiateAuth", challenge(ChallengeNameType.MFA_SETUP));

    assertEquals(new LoginChallenge(LoginStep.MFA_SETUP, "session-1"), login(cognito));
    assertEquals("ADMIN_USER_PASSWORD_AUTH", cognito.sent(0, "AuthFlow"));
  }

  @Test
  void theNamesOfCognitoDoNotReachTheApps() {
    FakeCognito cognito =
        answering("adminInitiateAuth", challenge(ChallengeNameType.SOFTWARE_TOKEN_MFA));

    assertEquals(new LoginChallenge(LoginStep.MFA_CODE, "session-1"), login(cognito));
  }

  @Test
  void aLoginThatSkipsMfaIsRejected() {
    AdminInitiateAuthResponse tokens =
        AdminInitiateAuthResponse.builder().authenticationResult(TOKENS).build();

    assertRejected(
        "LOGIN_NOT_SUPPORTED", () -> login(answering("adminInitiateAuth", tokens)));
    assertRejected(
        "LOGIN_NOT_SUPPORTED",
        () ->
            login(
                answering(
                    "adminInitiateAuth", challenge(ChallengeNameType.NEW_PASSWORD_REQUIRED))));
  }

  @Test
  void aWrongPasswordAndAnUnknownEmailLookTheSame() {
    for (Object failure :
        Set.of(NotAuthorizedException.builder().build(), UserNotFoundException.builder().build())) {
      assertRejected("LOGIN_REJECTED", () -> login(answering("adminInitiateAuth", failure)));
    }
  }

  @Test
  void theMfaCodeGivesTheTokens() {
    FakeCognito cognito = answering("adminRespondToAuthChallenge", completed());

    assertEquals(
        new SessionTokens("access", "id", Optional.of("refresh"), 900),
        sessionsOf(cognito).completeLogin(ANSWER));
    assertTrue(cognito.sent(0, "ChallengeResponses").contains("123456"));
  }

  @Test
  void aRefreshDoesNotNeedANewRefreshToken() {
    AuthenticationResultType renewed = TOKENS.toBuilder().refreshToken(null).build();
    FakeCognito cognito =
        answering(
            "adminInitiateAuth",
            AdminInitiateAuthResponse.builder().authenticationResult(renewed).build());

    assertEquals(Optional.empty(), sessionsOf(cognito).refresh("refresh").refreshToken());
  }

  @Test
  void theSecretOfTheAuthenticatorCanBeShownAsAQrCode() {
    MfaEnrolment enrolment =
        enrollerOf(
                answering(
                    "associateSoftwareToken",
                    AssociateSoftwareTokenResponse.builder()
                        .secretCode("ABC")
                        .session("session-2")
                        .build()))
            .start("session-1");

    assertEquals("otpauth://totp/UrbanMove?secret=ABC&issuer=UrbanMove", enrolment.otpauthUri());
    assertEquals("session-2", enrolment.session());
  }

  @Test
  void theFirstCodeFinishesTheLoginWithTheNewSession() {
    FakeCognito cognito =
        new FakeCognito(
            Map.of(
                "verifySoftwareToken",
                VerifySoftwareTokenResponse.builder().session("session-3").build(),
                "adminRespondToAuthChallenge",
                completed()));

    assertEquals("access", enrollerOf(cognito).verify(ANSWER).accessToken());
    assertEquals("session-3", cognito.sent(1, "Session"));
    assertEquals("MFA_SETUP", cognito.sent(1, "ChallengeName"));
  }

  @Test
  void aWrongMfaCodeIsRejected() {
    CognitoMfaEnroller enroller =
        enrollerOf(answering("verifySoftwareToken", CodeMismatchException.builder().build()));

    assertRejected("INVALID_MFA_CODE", () -> enroller.verify(ANSWER));
  }

  @Test
  void theRolesAreTheGroupsThatWeKnow() {
    AdminListGroupsForUserResponse groups =
        AdminListGroupsForUserResponse.builder()
            .groups(List.of(group("staff"), group("other")))
            .build();
    CognitoUserDirectory users =
        new CognitoUserDirectory(answering("adminListGroupsForUser", groups).client(), "pool");

    assertEquals(Set.of(Role.STAFF), users.rolesOf("user-1"));
  }

  @Test
  void aNewPasswordDoesNotHaveToBeChangedAgain() {
    FakeCognito cognito =
        answering("adminSetUserPassword", AdminSetUserPasswordResponse.builder().build());

    new CognitoUserDirectory(cognito.client(), "pool").setPassword("user-1", "New-Secret123");

    assertEquals("user-1", cognito.sent(0, "Username"));
    assertEquals("true", cognito.sent(0, "Permanent"));
  }

  @Test
  void aWeakNewPasswordIsRejected() {
    FakeCognito cognito =
        answering("adminSetUserPassword", InvalidPasswordException.builder().build());
    CognitoUserDirectory users = new CognitoUserDirectory(cognito.client(), "pool");

    assertRejected("WEAK_PASSWORD", () -> users.setPassword("user-1", "short"));
  }

  @Test
  void aFailureOfCognitoIsNotTheFaultOfTheUser() {
    FakeCognito broken = answering("adminInitiateAuth", InternalErrorException.builder().build());

    assertThrows(InternalErrorException.class, () -> login(broken));
  }

  @Test
  void aPasswordIsNeverWrittenInALog() {
    assertFalse(account(Optional.empty()).toString().contains("Secret123"));
    assertFalse(new LoginCredentials("ana@example.com", "Secret123").toString().contains("Secret"));
    assertFalse(new PasswordChange("user-1", "Secret123", "Secret456").toString().contains("Secret"));
  }

  private static LoginChallenge login(FakeCognito cognito) {
    return sessionsOf(cognito).login(new LoginCredentials("ana@example.com", "Secret123"));
  }

  private static void assertRejected(String code, Runnable request) {
    assertEquals(code, assertThrows(RejectedRequestException.class, request::run).code());
  }

  private static AccountRequest account(Optional<String> phone) {
    return new AccountRequest("ana@example.com", "Secret123", "Ana", phone);
  }

  private static AdminInitiateAuthResponse challenge(ChallengeNameType name) {
    return AdminInitiateAuthResponse.builder().challengeName(name).session("session-1").build();
  }

  private static GroupType group(String name) {
    return GroupType.builder().groupName(name).build();
  }

  private static AdminRespondToAuthChallengeResponse completed() {
    return AdminRespondToAuthChallengeResponse.builder().authenticationResult(TOKENS).build();
  }

  private static FakeCognito answering(String operation, Object answer) {
    return new FakeCognito(Map.of(operation, answer));
  }

  private static CognitoAccountRegistry registryOf(FakeCognito cognito) {
    return new CognitoAccountRegistry(cognito.client(), "client");
  }

  private static CognitoSessionProvider sessionsOf(FakeCognito cognito) {
    return new CognitoSessionProvider(cognito.client(), "pool", "client");
  }

  private static CognitoMfaEnroller enrollerOf(FakeCognito cognito) {
    return new CognitoMfaEnroller(cognito.client(), "pool", "client");
  }
}
