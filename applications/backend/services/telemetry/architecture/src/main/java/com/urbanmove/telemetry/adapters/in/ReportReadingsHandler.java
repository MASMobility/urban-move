package com.urbanmove.telemetry.adapters.in;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.SQSBatchResponse;
import com.amazonaws.services.lambda.runtime.events.SQSEvent;
import com.urbanmove.shared.adapters.in.SqsBatch;
import com.urbanmove.shared.application.BatchOutcome;
import com.urbanmove.shared.ports.out.ActivityLog;
import com.urbanmove.telemetry.configuration.ReadingReporterFactory;
import com.urbanmove.telemetry.ports.in.ReadingReporter;
import java.util.List;

public final class ReportReadingsHandler implements RequestHandler<SQSEvent, SQSBatchResponse> {

  private final ReadingReporter reporter;
  private final ActivityLog log;

  public ReportReadingsHandler() {
    this(ReadingReporterFactory.fromEnvironment());
  }

  ReportReadingsHandler(ReadingReporter reporter, ActivityLog log) {
    this.reporter = reporter;
    this.log = log;
  }

  private ReportReadingsHandler(ReadingReporterFactory factory) {
    this(factory.reporter(), factory.log());
  }

  @Override
  public SQSBatchResponse handleRequest(SQSEvent event, Context context) {
    SqsBatch batch = SqsBatch.of(event);
    List<ReceivedPackage> packages = packagesIn(batch);
    reporter.report(packages.stream().flatMap(ReceivedPackage::readings).toList());
    return batch.retryAllExcept(idsOfComplete(packages));
  }

  private List<ReceivedPackage> packagesIn(SqsBatch batch) {
    return BatchOutcome.ofEach(
            batch.messages(), message -> ReceivedPackage.open(message, log), log)
        .results();
  }

  private static List<String> idsOfComplete(List<ReceivedPackage> packages) {
    return packages.stream()
        .filter(ReceivedPackage::isComplete)
        .map(ReceivedPackage::messageId)
        .toList();
  }
}
