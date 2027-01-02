package com.urbanmove.identity.adapters.in.account;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.urbanmove.identity.InMemoryUserDirectory;
import com.urbanmove.identity.application.DirectoryAccountCloser;
import com.urbanmove.shared.RecordingActivityLog;
import com.urbanmove.shared.SampleSqsEvent;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DisableUserOnDeactivationHandlerTest {

  private final InMemoryUserDirectory users = new InMemoryUserDirectory().with("user-1");
  private final DisableUserOnDeactivationHandler deactivation =
      new DisableUserOnDeactivationHandler(new DirectoryAccountCloser(users), new RecordingActivityLog());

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
}
