package com.urbanmove.identity.adapters.in.account;

import static com.urbanmove.shared.SampleHttpEvent.signedIn;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import com.urbanmove.identity.InMemoryUserDirectory;
import com.urbanmove.identity.application.DirectoryRoleAssigner;
import com.urbanmove.identity.domain.model.Role;
import com.urbanmove.shared.RecordingActivityLog;
import com.urbanmove.shared.adapters.JsonDeserializer;
import com.urbanmove.shared.adapters.in.HttpAccess;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AccountHandlersTest {

  private static final HttpAccess EVERYONE = access("users", "staff", "admin");
  private static final HttpAccess ONLY_ADMIN = access("admin");

  private final InMemoryUserDirectory users =
      new InMemoryUserDirectory().with("user-1", Role.USERS).with("boss", Role.ADMIN);

  @Test
  void theCurrentUserComesFromTheToken() {
    APIGatewayV2HTTPResponse response =
        new GetCurrentUserHandler(users, EVERYONE)
            .handleRequest(signedIn("user-1", "[users]", null), null);

    assertEquals(
        JsonDeserializer.read(
            "{\"userId\":\"user-1\",\"email\":\"user-1@example.com\",\"role\":\"users\"}"),
        JsonDeserializer.read(response.getBody()));
  }

  @Test
  void theCurrentUserHasOnlyTheHighestRole() {
    APIGatewayV2HTTPResponse response =
        new GetCurrentUserHandler(users, EVERYONE)
            .handleRequest(signedIn("user-1", "[staff users]", null), null);

    assertEquals("staff", JsonDeserializer.read(response.getBody()).path("role").asText());
  }

  @Test
  void anAccountWithoutRoleIsRejected() {
    APIGatewayV2HTTPResponse response =
        new GetCurrentUserHandler(users, new HttpAccess(Optional.empty(), new RecordingActivityLog()))
            .handleRequest(signedIn("user-1", "[]", null), null);

    assertEquals(403, response.getStatusCode());
  }

  @Test
  void aNewRoleReplacesTheOldOne() {
    assertEquals(204, changeRole("boss", "[admin]", "user-1", "staff").getStatusCode());
    assertEquals(Set.of(Role.STAFF), users.rolesOf("user-1"));
  }

  @Test
  void givingTheSameRoleAgainChangesNothing() {
    changeRole("boss", "[admin]", "user-1", "users");

    assertEquals(Set.of(Role.USERS), users.rolesOf("user-1"));
  }

  @Test
  void nobodyCanPromoteThemselves() {
    assertEquals(403, changeRole("user-1", "[users]", "user-1", "admin").getStatusCode());
    assertEquals(Set.of(Role.USERS), users.rolesOf("user-1"));
  }

  @Test
  void anAdminGivesAndTakesAwayTheStaffRole() {
    changeRole("boss", "[admin]", "user-1", "staff");
    changeRole("boss", "[admin]", "user-1", "users");

    assertEquals(Set.of(Role.USERS), users.rolesOf("user-1"));
  }

  @Test
  void notEvenAnAdminCanCreateAnotherAdmin() {
    assertEquals(403, changeRole("boss", "[admin]", "user-1", "admin").getStatusCode());
    assertEquals(Set.of(Role.USERS), users.rolesOf("user-1"));
  }

  @Test
  void anAdminCannotLoseTheRoleThroughTheApi() {
    assertEquals(403, changeRole("boss", "[admin]", "boss", "users").getStatusCode());
    assertEquals(Set.of(Role.ADMIN), users.rolesOf("boss"));
  }

  @Test
  void anUnknownRoleOrUserIsRejected() {
    assertEquals(400, changeRole("boss", "[admin]", "user-1", "king").getStatusCode());
    assertEquals(404, changeRole("boss", "[admin]", "nobody", "staff").getStatusCode());
  }

  private APIGatewayV2HTTPResponse changeRole(
      String caller, String groups, String userId, String role) {
    return new SetUserRoleHandler(new DirectoryRoleAssigner(users), ONLY_ADMIN)
        .handleRequest(
            signedIn(caller, groups, "{\"role\":\"" + role + "\"}", Map.of("userId", userId)),
            null);
  }

  private static HttpAccess access(String... roles) {
    return new HttpAccess(Optional.of(List.of(roles)), new RecordingActivityLog());
  }
}
