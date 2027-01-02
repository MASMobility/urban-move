package com.urbanmove.identity.adapters.out;

import com.urbanmove.identity.domain.model.AccountRequest;
import com.urbanmove.identity.ports.out.AccountRegistry;
import java.util.List;
import java.util.stream.Stream;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AttributeType;

public record CognitoAccountRegistry(CognitoIdentityProviderClient cognito, String clientId)
    implements AccountRegistry {

  private static final CognitoRejectionTranslator REJECTIONS =
      CognitoRejectionTranslator.ofAccounts();

  @Override
  public String register(AccountRequest request) {
    return REJECTIONS.call(() -> signUp(request));
  }

  @Override
  public void confirm(String email, String code) {
    REJECTIONS.call(
        () ->
            cognito.confirmSignUp(
                call -> call.clientId(clientId).username(email).confirmationCode(code)));
  }

  @Override
  public void resendCode(String email) {
    REJECTIONS.call(
        () -> cognito.resendConfirmationCode(call -> call.clientId(clientId).username(email)));
  }

  private String signUp(AccountRequest request) {
    return cognito
        .signUp(
            call ->
                call.clientId(clientId)
                    .username(request.email())
                    .password(request.password())
                    .userAttributes(attributesOf(request)))
        .userSub();
  }

  private static List<AttributeType> attributesOf(AccountRequest request) {
    Stream<AttributeType> required =
        Stream.of(attribute("email", request.email()), attribute("name", request.name()));
    Stream<AttributeType> phone =
        request.phone().stream().map(number -> attribute("phone_number", number));
    return Stream.concat(required, phone).toList();
  }

  private static AttributeType attribute(String name, String value) {
    return AttributeType.builder().name(name).value(value).build();
  }
}
