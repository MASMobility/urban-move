package com.urbanmove.datalake.ingest.adapters.in;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.SQSBatchResponse;
import com.amazonaws.services.lambda.runtime.events.SQSEvent;
import com.urbanmove.datalake.ingest.configuration.EventArchiveFactory;
import com.urbanmove.datalake.ingest.domain.model.ArrivedEvent;
import com.urbanmove.datalake.ingest.ports.in.EventArchive;
import com.urbanmove.shared.adapters.in.SqsBatch;
import com.urbanmove.shared.application.BatchOutcome;
import com.urbanmove.shared.ports.out.ActivityLog;
import java.util.List;

public final class IngestEventsHandler implements RequestHandler<SQSEvent, SQSBatchResponse> {

  private final EventArchive archive;
  private final ActivityLog log;

  public IngestEventsHandler() {
    this(EventArchiveFactory.fromEnvironment());
  }

  IngestEventsHandler(EventArchive archive, ActivityLog log) {
    this.archive = archive;
    this.log = log;
  }

  private IngestEventsHandler(EventArchiveFactory factory) {
    this(factory.archive(), factory.log());
  }

  @Override
  public SQSBatchResponse handleRequest(SQSEvent event, Context context) {
    SqsBatch batch = SqsBatch.of(event);
    return batch.retryAllExcept(archive.store(eventsIn(batch)));
  }

  private List<ArrivedEvent> eventsIn(SqsBatch batch) {
    return BatchOutcome.ofEach(batch.messages(), BusEventParser::parse, log).results();
  }
}
