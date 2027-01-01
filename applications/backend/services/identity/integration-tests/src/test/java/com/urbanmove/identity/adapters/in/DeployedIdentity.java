package com.urbanmove.identity.adapters.in;

import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.urbanmove.identity.adapters.in.account.ChangePasswordHandler;
import com.urbanmove.identity.adapters.in.account.DisableUserOnDeactivationHandler;
import com.urbanmove.identity.adapters.in.account.GetCurrentUserHandler;
import com.urbanmove.identity.adapters.in.account.SetUserRoleHandler;
import com.urbanmove.identity.adapters.in.mfa.CompleteMfaLoginHandler;
import com.urbanmove.identity.adapters.in.mfa.StartMfaSetupHandler;
import com.urbanmove.identity.adapters.in.mfa.VerifyMfaSetupHandler;
import com.urbanmove.identity.adapters.in.registration.ConfirmRegistrationHandler;
import com.urbanmove.identity.adapters.in.registration.PostConfirmationHandler;
import com.urbanmove.identity.adapters.in.registration.RegisterUserHandler;
import com.urbanmove.identity.adapters.in.registration.ResendConfirmationCodeHandler;
import com.urbanmove.identity.adapters.in.session.LoginHandler;
import com.urbanmove.identity.adapters.in.session.LogoutHandler;
import com.urbanmove.identity.adapters.in.session.RefreshSessionHandler;
import com.urbanmove.identity.configuration.IdentityFactory;
import com.urbanmove.shared.RecordingActivityLog;
import com.urbanmove.shared.SampleHttpEvent;
import com.urbanmove.shared.SampleSqsEvent;
import com.urbanmove.shared.adapters.JsonDeserializer;
import com.urbanmove.shared.adapters.in.HttpAccess;
import com.urbanmove.shared.adapters.in.HttpEndpoint;
import com.urbanmove.shared.configuration.AwsClientFactory;
import com.urbanmove.shared.configuration.LambdaConfiguration;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AttributeType;

final class DeployedIdentity {

  private static final HttpAccess OPEN = access(Optional.empty());
  private static final HttpAccess ANY_ROLE = access(Optional.of(List.of("users", "staff", "admin")));
  private static final HttpAccess ONLY_ADMIN = access(Optional.of(List.of("admin")));

  private final CognitoIdentityProviderClient cognito =
      AwsClientFactory.create(CognitoIdentityProviderClient.builder());
  private final String poolId;
  private final IdentityFactory factory;

  DeployedIdentity(String prefix, String adminEmail) {
    this.poolId = poolNamed(prefix + "-users");
    this.factory =
        new IdentityFactory(
            cognito,
            new LambdaConfiguration(
                Map.of(
                    "USER_POOL_ID", poolId,
                    "USER_POOL_CLIENT_ID", clientNamed(prefix + "-users-apps"),
                    "SIGN_UP_CLIENT_ID", clientNamed(prefix + "-users-sign-up"),
                    "EVENT_BUS_NAME", prefix + "-bus",
                    "ADMIN_EMAIL", adminEmail)));
  }

  APIGatewayV2HTTPResponse register(String email, String password) {
    return send(
        new RegisterUserHandler(factory.accounts(), OPEN),
        Map.of("email", email, "password", password, "name", "Test"));
  }

  APIGatewayV2HTTPResponse confirm(String email, String code) {
    return send(
        new ConfirmRegistrationHandler(factory.accounts(), OPEN),
        Map.of("email", email, "code", code));
  }

  APIGatewayV2HTTPResponse resendCode(String email) {
    return send(
        new ResendConfirmationCodeHandler(factory.accounts(), OPEN), Map.of("email", email));
  }

  void changeDirectlyInCognito(String accessToken, String attribute, String value) {
    AttributeType change = AttributeType.builder().name(attribute).value(value).build();
    cognito.updateUserAttributes(call -> call.accessToken(accessToken).userAttributes(change));
  }

  void confirmWithoutTheEmail(String userId) {
    cognito.adminConfirmSignUp(call -> call.userPoolId(poolId).username(userId));
    new PostConfirmationHandler(factory.registrationCompleter())
        .handleRequest(
            Map.of("triggerSource", "PostConfirmation_ConfirmSignUp", "userName", userId), null);
  }

  APIGatewayV2HTTPResponse login(String email, String password) {
    return send(
        new LoginHandler(factory.sessions(), OPEN), Map.of("email", email, "password", password));
  }

  APIGatewayV2HTTPResponse startMfaSetup(String session) {
    return send(new StartMfaSetupHandler(factory.mfa(), OPEN), Map.of("session", session));
  }

  APIGatewayV2HTTPResponse verifyMfaSetup(String email, String session, String code) {
    return send(
        new VerifyMfaSetupHandler(factory.mfa(), OPEN),
        Map.of("email", email, "session", session, "code", code));
  }

  APIGatewayV2HTTPResponse completeLogin(String email, String session, String code) {
    return send(
        new CompleteMfaLoginHandler(factory.sessions(), OPEN),
        Map.of("email", email, "session", session, "code", code));
  }

  APIGatewayV2HTTPResponse refresh(String refreshToken) {
    return send(
        new RefreshSessionHandler(factory.sessions(), OPEN), Map.of("refreshToken", refreshToken));
  }

  APIGatewayV2HTTPResponse logout(String accessToken) {
    return new LogoutHandler(factory.users(), ANY_ROLE)
        .handleRequest(signedIn(accessToken, null, Map.of()), null);
  }

  APIGatewayV2HTTPResponse currentUser(String accessToken) {
    return new GetCurrentUserHandler(factory.users(), ANY_ROLE)
        .handleRequest(signedIn(accessToken, null, Map.of()), null);
  }

  APIGatewayV2HTTPResponse changeRole(String accessToken, String userId, String role) {
    return new SetUserRoleHandler(factory.roleAssigner(), ONLY_ADMIN)
        .handleRequest(
            signedIn(accessToken, jsonOf(Map.of("role", role)), Map.of("userId", userId)), null);
  }

  APIGatewayV2HTTPResponse changePassword(
      String accessToken, String currentPassword, String newPassword) {
    String body = jsonOf(Map.of("currentPassword", currentPassword, "newPassword", newPassword));
    return new ChangePasswordHandler(factory.passwordChanger(), ANY_ROLE)
        .handleRequest(signedIn(accessToken, body, Map.of()), null);
  }

  void deactivate(String userId) {
    new DisableUserOnDeactivationHandler(factory.accountCloser(), new RecordingActivityLog())
        .handleRequest(
            SampleSqsEvent.of("{\"detail\":{\"data\":{\"userId\":\"%s\"}}}".formatted(userId)),
            null);
  }

  private String poolNamed(String name) {
    return cognito.listUserPoolsPaginator(call -> call.maxResults(60)).userPools().stream()
        .filter(pool -> pool.name().equals(name))
        .findFirst()
        .orElseThrow(() -> new IllegalStateException("There is no user pool " + name))
        .id();
  }

  private String clientNamed(String name) {
    return cognito.listUserPoolClients(call -> call.userPoolId(poolId)).userPoolClients().stream()
        .filter(client -> client.clientName().equals(name))
        .findFirst()
        .orElseThrow(() -> new IllegalStateException("There is no app client " + name))
        .clientId();
  }

  private static HttpAccess access(Optional<List<String>> roles) {
    return new HttpAccess(roles, new RecordingActivityLog());
  }

  private static APIGatewayV2HTTPResponse send(HttpEndpoint handler, Map<String, String> body) {
    return handler.handleRequest(SampleHttpEvent.withBody(jsonOf(body)), null);
  }

  private static APIGatewayV2HTTPEvent signedIn(
      String accessToken, String body, Map<String, String> pathParameters) {
    JsonNode claims = claimsOf(accessToken);
    return SampleHttpEvent.signedIn(
        claims.path("sub").asText(),
        claims.path("cognito:groups").toString(),
        body,
        pathParameters);
  }

  private static JsonNode claimsOf(String token) {
    byte[] payload = Base64.getUrlDecoder().decode(token.split("\\.")[1]);
    return JsonDeserializer.read(new String(payload, StandardCharsets.UTF_8));
  }

  private static String jsonOf(Map<String, String> fields) {
    return new ObjectMapper().valueToTree(fields).toString();
  }
}
