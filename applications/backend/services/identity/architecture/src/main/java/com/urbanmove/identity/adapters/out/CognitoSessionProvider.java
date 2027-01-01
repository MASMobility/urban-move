package com.urbanmove.identity.adapters.out;

import com.urbanmove.identity.domain.model.LoginChallenge;
import com.urbanmove.identity.domain.model.LoginCredentials;
import com.urbanmove.identity.domain.model.LoginStep;
import com.urbanmove.identity.domain.model.MfaAnswer;
import com.urbanmove.identity.domain.model.SessionTokens;
import com.urbanmove.identity.ports.out.SessionProvider;
import com.urbanmove.shared.domain.model.RejectedRequestException;
import com.urbanmove.shared.domain.model.RejectionReason;
import java.util.Map;
import java.util.Optional;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminInitiateAuthResponse;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminRespondToAuthChallengeResponse;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AuthFlowType;
import software.amazon.awssdk.services.cognitoidentityprovider.model.ChallengeNameType;

public record CognitoSessionProvider(
    CognitoIdentityProviderClient cognito, String poolId, String clientId)
    implements SessionProvider {

  private static final CognitoRejectionTranslator REJECTIONS =
      CognitoRejectionTranslator.ofSessions();
  private static final Map<ChallengeNameType, LoginStep> STEPS =
      Map.of(
          ChallengeNameType.SOFTWARE_TOKEN_MFA, LoginStep.MFA_CODE,
          ChallengeNameType.MFA_SETUP, LoginStep.MFA_SETUP);

  @Override
  public LoginChallenge login(LoginCredentials credentials) {
    Map<String, String> parameters =
        Map.of("USERNAME", credentials.email(), "PASSWORD", credentials.password());
    return challengeIn(authenticate(AuthFlowType.ADMIN_USER_PASSWORD_AUTH, parameters));
  }

  @Override
  public SessionTokens completeLogin(MfaAnswer answer) {
    return CognitoTokenReader.read(
        REJECTIONS.call(() -> respond(answer)).authenticationResult());
  }

  @Override
  public SessionTokens refresh(String refreshToken) {
    Map<String, String> parameters = Map.of("REFRESH_TOKEN", refreshToken);
    return CognitoTokenReader.read(
        authenticate(AuthFlowType.REFRESH_TOKEN_AUTH, parameters).authenticationResult());
  }

  private AdminInitiateAuthResponse authenticate(
      AuthFlowType flow, Map<String, String> parameters) {
    return REJECTIONS.call(
        () ->
            cognito.adminInitiateAuth(
                call ->
                    call.userPoolId(poolId)
                        .clientId(clientId)
                        .authFlow(flow)
                        .authParameters(parameters)));
  }

  private AdminRespondToAuthChallengeResponse respond(MfaAnswer answer) {
    return cognito.adminRespondToAuthChallenge(
        call ->
            call.userPoolId(poolId)
                .clientId(clientId)
                .challengeName(ChallengeNameType.SOFTWARE_TOKEN_MFA)
                .session(answer.session())
                .challengeResponses(
                    Map.of("USERNAME", answer.email(), "SOFTWARE_TOKEN_MFA_CODE", answer.code())));
  }

  private static LoginChallenge challengeIn(AdminInitiateAuthResponse response) {
    return Optional.ofNullable(response.challengeName())
        .map(STEPS::get)
        .map(step -> new LoginChallenge(step, response.session()))
        .orElseThrow(CognitoSessionProvider::notSupported);
  }

  private static RejectedRequestException notSupported() {
    return new RejectedRequestException(
        RejectionReason.UNAUTHENTICATED, "LOGIN_NOT_SUPPORTED", "This account cannot log in here");
  }
}
