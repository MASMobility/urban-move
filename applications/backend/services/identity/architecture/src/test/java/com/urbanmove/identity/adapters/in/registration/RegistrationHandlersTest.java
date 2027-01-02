package com.urbanmove.identity.adapters.in.registration;

import static com.urbanmove.identity.AnswerAssertions.assertAnswer;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.urbanmove.identity.domain.model.AccountRequest;
import com.urbanmove.identity.ports.out.AccountRegistry;
import com.urbanmove.shared.RecordingActivityLog;
import com.urbanmove.shared.adapters.in.HttpAccess;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class RegistrationHandlersTest implements AccountRegistry {

  private static final HttpAccess OPEN =
      new HttpAccess(Optional.empty(), new RecordingActivityLog());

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
}
