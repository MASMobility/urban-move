package com.urbanmove.identity.adapters.in.registration;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.urbanmove.identity.configuration.IdentityFactory;
import com.urbanmove.identity.ports.in.RegistrationCompleter;
import java.util.Map;

public final class PostConfirmationHandler
    implements RequestHandler<Map<String, Object>, Map<String, Object>> {

  private static final String NEW_ACCOUNT = "PostConfirmation_ConfirmSignUp";

  private final RegistrationCompleter registrations;

  public PostConfirmationHandler() {
    this(IdentityFactory.fromEnvironment().registrationCompleter());
  }

  public PostConfirmationHandler(RegistrationCompleter registrations) {
    this.registrations = registrations;
  }

  @Override
  public Map<String, Object> handleRequest(Map<String, Object> event, Context context) {
    if (NEW_ACCOUNT.equals(event.get("triggerSource"))) {
      registrations.complete((String) event.get("userName"));
    }
    return event;
  }
}
