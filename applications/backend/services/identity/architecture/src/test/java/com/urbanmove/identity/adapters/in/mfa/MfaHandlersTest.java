package com.urbanmove.identity.adapters.in.mfa;

import static com.urbanmove.identity.AnswerAssertions.assertAnswer;

import com.urbanmove.identity.domain.model.LoginChallenge;
import com.urbanmove.identity.domain.model.LoginCredentials;
import com.urbanmove.identity.domain.model.MfaAnswer;
import com.urbanmove.identity.domain.model.MfaEnrolment;
import com.urbanmove.identity.domain.model.SessionTokens;
import com.urbanmove.identity.ports.out.MfaEnroller;
import com.urbanmove.identity.ports.out.SessionProvider;
import com.urbanmove.shared.RecordingActivityLog;
import com.urbanmove.shared.adapters.in.HttpAccess;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MfaHandlersTest implements SessionProvider, MfaEnroller {

  private static final HttpAccess OPEN =
      new HttpAccess(Optional.empty(), new RecordingActivityLog());
  private static final String CODE =
      "{\"email\":\"ana@example.com\",\"session\":\"s1\",\"code\":\"123456\"}";
  private static final String TOKENS =
      "{\"accessToken\":\"a\",\"idToken\":\"i\",\"refreshToken\":\"r\",\"expiresIn\":900}";

  @Test
  void theCodeOfTheAuthenticatorCompletesTheLogin() {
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

  @Override
  public LoginChallenge login(LoginCredentials credentials) {
    throw new UnsupportedOperationException();
  }

  @Override
  public SessionTokens completeLogin(MfaAnswer answer) {
    return new SessionTokens("a", "i", Optional.of("r"), 900);
  }

  @Override
  public SessionTokens refresh(String refreshToken) {
    throw new UnsupportedOperationException();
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
