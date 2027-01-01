package com.urbanmove.identity.adapters.in.account;

import static com.urbanmove.shared.SampleHttpEvent.signedIn;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.urbanmove.identity.InMemoryUserDirectory;
import com.urbanmove.identity.application.DirectoryPasswordChanger;
import com.urbanmove.identity.domain.model.LoginChallenge;
import com.urbanmove.identity.domain.model.LoginCredentials;
import com.urbanmove.identity.domain.model.LoginStep;
import com.urbanmove.identity.domain.model.MfaAnswer;
import com.urbanmove.identity.domain.model.Role;
import com.urbanmove.identity.domain.model.SessionTokens;
import com.urbanmove.identity.ports.out.SessionProvider;
import com.urbanmove.shared.RecordingActivityLog;
import com.urbanmove.shared.adapters.in.HttpAccess;
import com.urbanmove.shared.domain.model.RejectedRequestException;
import com.urbanmove.shared.domain.model.RejectionReason;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ChangePasswordHandlerTest implements SessionProvider {

  private static final LoginCredentials CORRECT =
      new LoginCredentials("user-1@example.com", "Old-Secret1");
  private static final HttpAccess SIGNED_IN =
      new HttpAccess(Optional.of(List.of("users")), new RecordingActivityLog());

  private final InMemoryUserDirectory users =
      new InMemoryUserDirectory().with("user-1", Role.USERS);

  @Test
  void theNewPasswordIsSavedAndEverySessionIsClosed() {
    assertEquals(204, change("{\"currentPassword\":\"Old-Secret1\",\"newPassword\":\"New-1\"}"));
    assertEquals(Map.of("user-1", "New-1"), users.passwords);
    assertEquals(Set.of("user-1"), users.signedOut);
  }

  @Test
  void aStolenTokenIsNotEnoughToChangeThePassword() {
    assertEquals(401, change("{\"currentPassword\":\"Guess\",\"newPassword\":\"New-1\"}"));
    assertEquals(Map.of(), users.passwords);
    assertEquals(Set.of(), users.signedOut);
  }

  @Test
  void bothPasswordsAreNeeded() {
    assertEquals(400, change("{\"newPassword\":\"New-1\"}"));
    assertEquals(400, change("{\"currentPassword\":\"Old-Secret1\"}"));
  }

  @Override
  public LoginChallenge login(LoginCredentials credentials) {
    if (!credentials.equals(CORRECT)) {
      throw new RejectedRequestException(
          RejectionReason.UNAUTHENTICATED, "LOGIN_REJECTED", "Log in again");
    }
    return new LoginChallenge(LoginStep.MFA_CODE, "session-1");
  }

  @Override
  public SessionTokens completeLogin(MfaAnswer answer) {
    throw new UnsupportedOperationException();
  }

  @Override
  public SessionTokens refresh(String refreshToken) {
    throw new UnsupportedOperationException();
  }

  private int change(String body) {
    return new ChangePasswordHandler(new DirectoryPasswordChanger(users, this), SIGNED_IN)
        .handleRequest(signedIn("user-1", "[users]", body), null)
        .getStatusCode();
  }
}
