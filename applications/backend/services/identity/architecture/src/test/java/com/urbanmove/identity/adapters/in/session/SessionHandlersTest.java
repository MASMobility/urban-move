package com.urbanmove.identity.adapters.in.session;

import static com.urbanmove.identity.AnswerAssertions.assertAnswer;
import static com.urbanmove.shared.SampleHttpEvent.signedIn;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import com.urbanmove.identity.InMemoryUserDirectory;
import com.urbanmove.identity.domain.model.LoginChallenge;
import com.urbanmove.identity.domain.model.LoginCredentials;
import com.urbanmove.identity.domain.model.LoginStep;
import com.urbanmove.identity.domain.model.MfaAnswer;
import com.urbanmove.identity.domain.model.Role;
import com.urbanmove.identity.domain.model.SessionTokens;
import com.urbanmove.identity.ports.out.SessionProvider;
import com.urbanmove.shared.RecordingActivityLog;
import com.urbanmove.shared.adapters.in.HttpAccess;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SessionHandlersTest implements SessionProvider {

  private static final HttpAccess OPEN =
      new HttpAccess(Optional.empty(), new RecordingActivityLog());
  private static final HttpAccess SIGNED_IN =
      new HttpAccess(Optional.of(List.of("users")), new RecordingActivityLog());

  @Test
  void loggingInNeedsTheMfaCode() {
    assertAnswer(
        200,
        "{\"challenge\":\"MFA_CODE\",\"session\":\"s1\"}",
        new LoginHandler(this, OPEN),
        "{\"email\":\"ana@example.com\",\"password\":\"Secret123\"}");
  }

  @Test
  void refreshingLeavesOutTheRefreshToken() {
    assertAnswer(
        200,
        "{\"accessToken\":\"a\",\"idToken\":\"i\",\"expiresIn\":900}",
        new RefreshSessionHandler(this, OPEN),
        "{\"refreshToken\":\"r\"}");
  }

  @Test
  void loggingOutClosesOnlyTheSessionsOfThePersonWhoAsks() {
    InMemoryUserDirectory users = new InMemoryUserDirectory().with("user-1", Role.USERS);

    APIGatewayV2HTTPResponse response =
        new LogoutHandler(users, SIGNED_IN)
            .handleRequest(signedIn("user-1", "[users]", null), null);

    assertEquals(204, response.getStatusCode());
    assertEquals(Set.of("user-1"), users.signedOut);
  }

  @Override
  public LoginChallenge login(LoginCredentials credentials) {
    return new LoginChallenge(LoginStep.MFA_CODE, "s1");
  }

  @Override
  public SessionTokens completeLogin(MfaAnswer answer) {
    throw new UnsupportedOperationException();
  }

  @Override
  public SessionTokens refresh(String refreshToken) {
    return new SessionTokens("a", "i", Optional.empty(), 900);
  }
}
