package com.urbanmove.identity.adapters.in;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.urbanmove.identity.InMemoryUserDirectory;
import com.urbanmove.identity.application.AccountCloser;
import com.urbanmove.identity.application.RegistrationCompleter;
import com.urbanmove.identity.domain.model.RegisteredUser;
import com.urbanmove.identity.domain.model.Role;
import com.urbanmove.identity.domain.rules.FirstRoleRule;
import com.urbanmove.shared.RecordingActivityLog;
import com.urbanmove.shared.SampleSqsEvent;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class EventHandlersTest {

  private static final Instant NOW = Instant.parse("2026-12-31T10:00:00Z");

  private final InMemoryUserDirectory users = new InMemoryUserDirectory().with("user-1");
  private final List<RegisteredUser> announced = new ArrayList<>();
  private final PostConfirmationHandler confirmation =
      new PostConfirmationHandler(
          new RegistrationCompleter(
              users,
              announced::add,
              new FirstRoleRule(Optional.of("Boss@example.com")),
              Clock.fixed(NOW, ZoneOffset.UTC)));
  private final DisableUserOnDeactivationHandler deactivation =
      new DisableUserOnDeactivationHandler(new AccountCloser(users), new RecordingActivityLog());

  @Test
  void aConfirmedAccountGetsItsRoleAndIsAnnounced() {
    Map<String, Object> event = confirmed("PostConfirmation_ConfirmSignUp", "user-1");

    assertEquals(event, confirmation.handleRequest(event, null));
    assertEquals(Set.of(Role.USERS), users.rolesOf("user-1"));
    assertEquals(List.of(new RegisteredUser("user-1", Role.USERS, NOW)), announced);
  }

  @Test
  void theConfiguredEmailIsTheAdmin() {
    users.with("boss");

    confirmation.handleRequest(confirmed("PostConfirmation_ConfirmSignUp", "boss"), null);

    assertEquals(Set.of(Role.ADMIN), users.rolesOf("boss"));
    assertEquals(Role.ADMIN, announced.get(0).role());
  }

  @Test
  void withoutAConfiguredEmailNobodyIsAdmin() {
    FirstRoleRule rule = new FirstRoleRule(Optional.empty());

    assertEquals(Role.USERS, rule.roleOf("boss@example.com"));
  }

  @Test
  void theEmailOfTheAdminIsNeverWrittenInALog() {
    assertFalse(new FirstRoleRule(Optional.of("boss@example.com")).toString().contains("boss"));
  }

  @Test
  void aRetryAnnouncesTheSameEvent() {
    confirmation.handleRequest(confirmed("PostConfirmation_ConfirmSignUp", "user-1"), null);
    confirmation.handleRequest(confirmed("PostConfirmation_ConfirmSignUp", "user-1"), null);

    assertEquals(1, announced.stream().map(RegisteredUser::eventId).distinct().count());
  }

  @Test
  void twoPeopleNeverShareAnEvent() {
    RegisteredUser ana = new RegisteredUser("user-1", Role.USERS, NOW);
    RegisteredUser luis = new RegisteredUser("user-2", Role.USERS, NOW);

    assertNotEquals(ana.eventId(), luis.eventId());
  }

  @Test
  void aNewPasswordIsNotANewAccount() {
    confirmation.handleRequest(confirmed("PostConfirmation_ConfirmForgotPassword", "user-1"), null);

    assertEquals(List.of(), announced);
    assertEquals(Set.of(), users.rolesOf("user-1"));
  }

  @Test
  void anAccountWithoutRoleIsNotAnnounced() {
    Map<String, Object> event = confirmed("PostConfirmation_ConfirmSignUp", "nobody");

    assertThrows(RuntimeException.class, () -> confirmation.handleRequest(event, null));
    assertEquals(List.of(), announced);
  }

  @Test
  void aDeactivatedProfileCanNoLongerEnter() {
    assertEquals(List.of(), deactivate("user-1"));
    assertEquals(Set.of("user-1"), users.disabled);
    assertEquals(Set.of("user-1"), users.signedOut);
  }

  @Test
  void onlyTheMessageThatFailsIsDeliveredAgain() {
    assertEquals(List.of("message-0"), deactivate("nobody", "user-1"));
    assertEquals(Set.of("user-1"), users.disabled);
  }

  private List<String> deactivate(String... userIds) {
    String[] bodies =
        List.of(userIds).stream()
            .map("{\"detail\":{\"data\":{\"userId\":\"%s\",\"requestedBy\":\"user\"}}}"::formatted)
            .toArray(String[]::new);
    return SampleSqsEvent.failedIds(
        deactivation.handleRequest(SampleSqsEvent.of(bodies), null));
  }

  private static Map<String, Object> confirmed(String source, String userId) {
    return Map.of("triggerSource", source, "userName", userId, "response", Map.of());
  }
}
