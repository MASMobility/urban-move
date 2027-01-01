package com.urbanmove.identity.adapters.in;

import static com.urbanmove.shared.SampleHttpEvent.withBody;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import com.urbanmove.identity.domain.model.AccountRequest;
import com.urbanmove.identity.domain.model.LoginChallenge;
import com.urbanmove.identity.domain.model.LoginCredentials;
import com.urbanmove.identity.domain.model.MfaAnswer;
import com.urbanmove.identity.domain.model.MfaEnrolment;
import com.urbanmove.identity.domain.model.SessionTokens;
import com.urbanmove.identity.ports.out.AccountRegistry;
import com.urbanmove.identity.ports.out.MfaEnroller;
import com.urbanmove.identity.ports.out.SessionProvider;
import com.urbanmove.shared.RecordingActivityLog;
import com.urbanmove.shared.adapters.JsonDeserializer;
import com.urbanmove.shared.adapters.in.HttpAccess;
import com.urbanmove.shared.adapters.in.HttpEndpoint;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PublicHandlersTest implements AccountRegistry, SessionProvider, MfaEnroller {

  private static final HttpAccess OPEN =
      new HttpAccess(Optional.empty(), new RecordingActivityLog());
  private static final String CODE =
      "{\"email\":\"ana@example.com\",\"session\":\"s1\",\"code\":\"123456\"}";
  private static final String TOKENS =
      "{\"accessToken\":\"a\",\"idToken\":\"i\",\"refreshToken\":\"r\",\"expiresIn\":900}";

  private final List<String> newCodes = new ArrayList<>();

  @Test
  void registering() {
    String body = "{\"email\":\"ana@example.com\",\"password\":\"Secret123\",\"name\":\"Ana\"}";

    assertAnswer(201, "{\"userId\":\"user-1\"}", new RegisterUserHandler(this, OPEN), body);
    assertAnswer(
        204,
        "",
        new ConfirmRegistrationHandler(this, OPEN),
        "{\"email\":\"ana@example.com\",\"code\":\"123456\"}");
  }

  @Test
  void askingForAnotherCodeOnlyNeedsTheEmail() {
    ResendConfirmationCodeHandler handler = new ResendConfirmationCodeHandler(this, OPEN);

    assertAnswer(204, "", handler, "{\"email\":\"ana@example.com\"}");
    assertEquals(List.of("ana@example.com"), newCodes);
  }

  @Test
  void loggingInNeedsTheMfaCode() {
    assertAnswer(
        200,
        "{\"challenge\":\"SOFTWARE_TOKEN_MFA\",\"session\":\"s1\"}",
        new LoginHandler(this, OPEN),
        "{\"email\":\"ana@example.com\",\"password\":\"Secret123\"}");
    assertAnswer(200, TOKENS, new CompleteMfaLoginHandler(this, OPEN), CODE);
  }

  @Test
  void enrollingTheAuthenticator() {
    assertAnswer(
        200,
        "{\"secretCode\":\"ABC\",\"session\":\"s2\","
            + "\"otpauthUri\":\"otpauth://totp/UrbanMove?secret=ABC&issuer=UrbanMove\"}",
        new StartMfaSetupHandler(this, OPEN),
        "{\"session\":\"s1\"}");
    assertAnswer(200, TOKENS, new VerifyMfaSetupHandler(this, OPEN), CODE);
  }

  @Test
  void refreshingLeavesOutTheRefreshToken() {
    assertAnswer(
        200,
        "{\"accessToken\":\"a\",\"idToken\":\"i\",\"expiresIn\":900}",
        new RefreshSessionHandler(this, OPEN),
        "{\"refreshToken\":\"r\"}");
  }

  private static void assertAnswer(int status, String body, HttpEndpoint handler, String request) {
    APIGatewayV2HTTPResponse response = handler.handleRequest(withBody(request), null);

    assertEquals(status, response.getStatusCode());
    assertEquals(JsonDeserializer.read(body), JsonDeserializer.read(response.getBody()));
  }

  @Override
  public String register(AccountRequest request) {
    return "user-1";
  }

  @Override
  public void confirm(String email, String code) {}

  @Override
  public void resendCode(String email) {
    newCodes.add(email);
  }

  @Override
  public LoginChallenge login(LoginCredentials credentials) {
    return new LoginChallenge("SOFTWARE_TOKEN_MFA", "s1");
  }

  @Override
  public SessionTokens completeLogin(MfaAnswer answer) {
    return new SessionTokens("a", "i", Optional.of("r"), 900);
  }

  @Override
  public SessionTokens refresh(String refreshToken) {
    return new SessionTokens("a", "i", Optional.empty(), 900);
  }

  @Override
  public MfaEnrolment start(String session) {
    return new MfaEnrolment("ABC", "s2");
  }

  @Override
  public SessionTokens verify(MfaAnswer answer) {
    return completeLogin(answer);
  }
}
