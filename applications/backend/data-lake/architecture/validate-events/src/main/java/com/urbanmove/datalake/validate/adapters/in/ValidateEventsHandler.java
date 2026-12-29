package com.urbanmove.datalake.validate.adapters.in;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.SQSBatchResponse;
import com.amazonaws.services.lambda.runtime.events.SQSEvent;
import com.urbanmove.datalake.validate.configuration.FileValidatorFactory;
import com.urbanmove.datalake.validate.ports.in.FileValidator;
import com.urbanmove.shared.adapters.in.QueuedMessage;
import com.urbanmove.shared.adapters.in.SqsBatch;
import com.urbanmove.shared.application.BatchOutcome;
import com.urbanmove.shared.ports.out.ActivityLog;

public final class ValidateEventsHandler implements RequestHandler<SQSEvent, SQSBatchResponse> {

  private final FileValidator validator;
  private final ActivityLog log;

  public ValidateEventsHandler() {
    this(FileValidatorFactory.fromEnvironment());
  }

  ValidateEventsHandler(FileValidator validator, ActivityLog log) {
    this.validator = validator;
    this.log = log;
  }

  private ValidateEventsHandler(FileValidatorFactory factory) {
    this(factory.validator(), factory.log());
  }

  @Override
  public SQSBatchResponse handleRequest(SQSEvent event, Context context) {
    SqsBatch batch = SqsBatch.of(event);
    return batch.retryAllExcept(
        BatchOutcome.ofEach(batch.messages(), this::validate, log).results());
  }

  private String validate(QueuedMessage message) {
    NewFileNotification.parse(message.body()).keys().forEach(validator::validate);
    return message.id();
  }
}
