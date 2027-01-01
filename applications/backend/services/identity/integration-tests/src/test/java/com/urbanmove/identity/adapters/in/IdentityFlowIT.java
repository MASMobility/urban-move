package com.urbanmove.identity.adapters.in;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.urbanmove.shared.adapters.JsonDeserializer;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import software.amazon.awssdk.services.cognitoidentityprovider.model.NotAuthorizedException;

@EnabledIfEnvironmentVariable(named = "AWS_ENDPOINT_URL", matches = "https://127\\.0\\.0\\.1:\\d+")
@EnabledIfEnvironmentVariable(named = "IDENTITY_PREFIX", matches = ".+")
class IdentityFlowIT {

  private static final String PASSWORD = "Long-Test-Password-1";

  private final String bossEmail = newEmail("boss");
  private final DeployedIdentity identity =
      new DeployedIdentity(System.getenv("IDENTITY_PREFIX"), bossEmail);

  @Test
  void theAdminMakesAUserStaffAndNobodyElseCan() {
    Person boss = signUp(bossEmail);
    Person ana = signUp(newEmail("ana"));
    assertEquals("[\"admin\"]", rolesIn(boss.tokens()));
    assertEquals("[\"users\"]", rolesIn(ana.tokens()));

    assertStatus(403, identity.changeRole(accessOf(ana), ana.userId(), "staff"));
    assertStatus(403, identity.changeRole(accessOf(boss), ana.userId(), "admin"));
    assertStatus(403, identity.changeRole(accessOf(boss), boss.userId(), "users"));
    assertStatus(204, identity.changeRole(accessOf(boss), ana.userId(), "staff"));

    JsonNode staff = login(ana);
    assertEquals("[\"staff\"]", rolesIn(staff));
    assertStatus(403, identity.changeRole(accessOf(staff), boss.userId(), "users"));
  }

  @Test
  void refreshingTheSessionBringsTheNewRole() {
    Person boss = signUp(bossEmail);
    Person ana = signUp(newEmail("ana"));

    identity.changeRole(accessOf(boss), ana.userId(), "staff");

    assertEquals("[\"users\"]", rolesIn(ana.tokens()));
    assertEquals("[\"staff\"]", rolesIn(bodyOf(200, identity.refresh(refreshOf(ana)))));
  }

  @Test
  void anAccountNeedsItsEmailConfirmed() {
    String email = newEmail("ana");
    assertStatus(201, identity.register(email, PASSWORD));

    assertEquals("INVALID_CODE", codeIn(400, identity.confirm(email, "000000")));
    assertEquals("ACCOUNT_NOT_CONFIRMED", codeIn(401, identity.login(email, PASSWORD)));
  }

  @Test
  void anotherConfirmationCodeCanBeAskedFor() {
    String email = newEmail("ana");
    identity.register(email, PASSWORD);

    assertStatus(204, identity.resendCode(email));
  }

  @Test
  void nobodyChangesTheirDataBehindTheBackOfProfiles() {
    String token = accessOf(signUp(newEmail("ana")));

    for (String attribute : List.of("email", "name", "phone_number", "custom:pushEndpoint")) {
      assertThrows(
          NotAuthorizedException.class,
          () -> identity.changeDirectlyInCognito(token, attribute, "+34600000000"),
          attribute);
    }
  }

  @Test
  void aRepeatedEmailOrAWeakPasswordIsRejected() {
    String email = newEmail("ana");
    identity.register(email, PASSWORD);

    assertEquals("ACCOUNT_EXISTS", codeIn(409, identity.register(email, PASSWORD)));
    assertEquals("WEAK_PASSWORD", codeIn(400, identity.register(newEmail("luis"), "short")));
  }

  @Test
  void neitherAWrongPasswordNorAWrongCodeGivesTokens() {
    Person ana = signUp(newEmail("ana"));

    assertEquals("LOGIN_REJECTED", codeIn(401, identity.login(ana.email(), "Wrong-Password-1")));
    assertEquals(
        "INVALID_MFA_CODE",
        codeIn(401, identity.completeLogin(ana.email(), sessionOf(ana), "000000")));
  }

  @Test
  void afterLoggingOutTheSessionCannotBeRefreshed() {
    Person ana = signUp(newEmail("ana"));

    assertStatus(204, identity.logout(accessOf(ana)));

    assertStatus(401, identity.refresh(refreshOf(ana)));
  }

  @Test
  void aNewPasswordReplacesTheOldOneAndClosesEverySession() {
    Person ana = signUp(newEmail("ana"));
    String token = accessOf(ana);

    assertStatus(401, identity.changePassword(token, "Wrong-Password-1", "New-Password-1"));
    assertEquals("WEAK_PASSWORD", codeIn(400, identity.changePassword(token, PASSWORD, "short")));
    assertStatus(204, identity.changePassword(token, PASSWORD, "New-Password-1"));

    assertStatus(401, identity.login(ana.email(), PASSWORD));
    assertStatus(200, identity.login(ana.email(), "New-Password-1"));
    assertStatus(401, identity.refresh(refreshOf(ana)));
  }

  @Test
  void aDeactivatedPersonCannotLogIn() {
    Person ana = signUp(newEmail("ana"));

    identity.deactivate(ana.userId());

    assertStatus(401, identity.login(ana.email(), PASSWORD));
    assertStatus(401, identity.refresh(refreshOf(ana)));
  }

  private Person signUp(String email) {
    String userId = bodyOf(201, identity.register(email, PASSWORD)).path("userId").asText();
    identity.confirmWithoutTheEmail(userId);
    JsonNode challenge = bodyOf(200, identity.login(email, PASSWORD));
    assertEquals("MFA_SETUP", challenge.path("challenge").asText());
    JsonNode setup = bodyOf(200, identity.startMfaSetup(challenge.path("session").asText()));
    AuthenticatorApp app = new AuthenticatorApp(setup.path("secretCode").asText());
    String session = setup.path("session").asText();
    return new Person(
        userId, email, app, bodyOf(200, identity.verifyMfaSetup(email, session, app.nextCode())));
  }

  private JsonNode login(Person person) {
    return bodyOf(
        200, identity.completeLogin(person.email(), sessionOf(person), person.app().nextCode()));
  }

  private String sessionOf(Person person) {
    JsonNode challenge = bodyOf(200, identity.login(person.email(), PASSWORD));
    assertEquals("MFA_CODE", challenge.path("challenge").asText());
    return challenge.path("session").asText();
  }

  private String rolesIn(JsonNode tokens) {
    String token = tokens.path("accessToken").asText();
    return bodyOf(200, identity.currentUser(token)).path("roles").toString();
  }

  private static String accessOf(Person person) {
    return accessOf(person.tokens());
  }

  private static String accessOf(JsonNode tokens) {
    return tokens.path("accessToken").asText();
  }

  private static String refreshOf(Person person) {
    return person.tokens().path("refreshToken").asText();
  }

  private static String newEmail(String name) {
    return name + "-" + UUID.randomUUID() + "@example.com";
  }

  private static String codeIn(int status, APIGatewayV2HTTPResponse response) {
    return bodyOf(status, response).path("code").asText();
  }

  private static JsonNode bodyOf(int status, APIGatewayV2HTTPResponse response) {
    assertStatus(status, response);
    return JsonDeserializer.read(response.getBody());
  }

  private static void assertStatus(int status, APIGatewayV2HTTPResponse response) {
    assertEquals(status, response.getStatusCode(), response.getBody());
  }

  private record Person(String userId, String email, AuthenticatorApp app, JsonNode tokens) {}
}
