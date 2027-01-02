package com.urbanmove.identity.adapters.out;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import software.amazon.awssdk.core.SdkField;
import software.amazon.awssdk.core.SdkPojo;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;

final class FakeCognito implements InvocationHandler {

  final List<SdkPojo> requests = new ArrayList<>();
  private final Map<String, Object> answers;

  FakeCognito(Map<String, Object> answers) {
    this.answers = answers;
  }

  CognitoIdentityProviderClient client() {
    return (CognitoIdentityProviderClient)
        Proxy.newProxyInstance(
            getClass().getClassLoader(), new Class<?>[] {CognitoIdentityProviderClient.class}, this);
  }

  String sent(int request, String field) {
    return valueOf(requests.get(request), field).toString();
  }

  @Override
  public Object invoke(Object proxy, Method method, Object[] arguments) throws Throwable {
    if (arguments[0] instanceof Consumer) {
      return InvocationHandler.invokeDefault(proxy, method, arguments);
    }
    requests.add((SdkPojo) arguments[0]);
    return answerTo(method.getName());
  }

  private Object answerTo(String operation) throws Throwable {
    Object answer = Optional.ofNullable(answers.get(operation)).orElseThrow();
    if (answer instanceof Throwable failure) {
      throw failure;
    }
    return answer;
  }

  private static Object valueOf(SdkPojo request, String field) {
    return request.sdkFields().stream()
        .filter(candidate -> candidate.memberName().equals(field))
        .map(candidate -> read(candidate, request))
        .findFirst()
        .orElseThrow();
  }

  private static Object read(SdkField<?> field, SdkPojo request) {
    return field.getValueOrDefault(request);
  }
}
