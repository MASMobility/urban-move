package com.urbanmove.identity.adapters.in.account;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.SQSBatchResponse;
import com.amazonaws.services.lambda.runtime.events.SQSEvent;
import com.urbanmove.identity.configuration.IdentityFactory;
import com.urbanmove.identity.ports.in.AccountCloser;
import com.urbanmove.shared.adapters.JsonDeserializer;
import com.urbanmove.shared.adapters.in.QueuedMessage;
import com.urbanmove.shared.adapters.in.SqsBatch;
import com.urbanmove.shared.application.BatchOutcome;
import com.urbanmove.shared.ports.out.ActivityLog;

public final class DisableUserOnDeactivationHandler
    implements RequestHandler<SQSEvent, SQSBatchResponse> {

  private final AccountCloser accounts;
  private final ActivityLog log;

  public DisableUserOnDeactivationHandler() {
    this(IdentityFactory.fromEnvironment());
  }

  public DisableUserOnDeactivationHandler(AccountCloser accounts, ActivityLog log) {
    this.accounts = accounts;
    this.log = log;
  }

  private DisableUserOnDeactivationHandler(IdentityFactory factory) {
    this(factory.accountCloser(), factory.log());
  }

  @Override
  public SQSBatchResponse handleRequest(SQSEvent event, Context context) {
    SqsBatch batch = SqsBatch.of(event);
    return batch.retryAllExcept(
        BatchOutcome.ofEach(batch.messages(), this::closeAccount, log).results());
  }

  private String closeAccount(QueuedMessage message) {
    accounts.close(userIdIn(message));
    return message.id();
  }

  private static String userIdIn(QueuedMessage message) {
    return JsonDeserializer.read(message.body()).required("detail").required("data")
        .required("userId").asText();
  }
}
