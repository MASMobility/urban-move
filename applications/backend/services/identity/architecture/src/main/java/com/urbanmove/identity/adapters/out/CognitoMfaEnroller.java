package com.urbanmove.identity.adapters.out;

import com.urbanmove.identity.domain.model.MfaAnswer;
import com.urbanmove.identity.domain.model.MfaEnrolment;
import com.urbanmove.identity.domain.model.SessionTokens;
import com.urbanmove.identity.ports.out.MfaEnroller;
import java.util.Map;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AssociateSoftwareTokenResponse;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AuthenticationResultType;
import software.amazon.awssdk.services.cognitoidentityprovider.model.ChallengeNameType;

public record CognitoMfaEnroller(
    CognitoIdentityProviderClient cognito, String poolId, String clientId) implements MfaEnroller {

  private static final CognitoRejectionTranslator REJECTIONS =
      CognitoRejectionTranslator.ofSessions();

  @Override
  public MfaEnrolment start(String session) {
    AssociateSoftwareTokenResponse secret =
        REJECTIONS.call(() -> cognito.associateSoftwareToken(call -> call.session(session)));
    return new MfaEnrolment(secret.secretCode(), secret.session());
  }

  @Override
  public SessionTokens verify(MfaAnswer answer) {
    return CognitoTokenReader.read(
        REJECTIONS.call(() -> finishLogin(answer.email(), sessionAfterChecking(answer))));
  }

  private String sessionAfterChecking(MfaAnswer answer) {
    return cognito
        .verifySoftwareToken(call -> call.session(answer.session()).userCode(answer.code()))
        .session();
  }

  private AuthenticationResultType finishLogin(String email, String session) {
    return cognito
        .adminRespondToAuthChallenge(
            call ->
                call.userPoolId(poolId)
                    .clientId(clientId)
                    .challengeName(ChallengeNameType.MFA_SETUP)
                    .session(session)
                    .challengeResponses(Map.of("USERNAME", email)))
        .authenticationResult();
  }
}
