package com.urbanmove.datalake.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.SQSBatchResponse;
import com.amazonaws.services.lambda.runtime.events.SQSEvent;
import com.amazonaws.services.lambda.runtime.events.SQSEvent.SQSMessage;
import com.urbanmove.shared.SampleSqsEvent;
import com.urbanmove.shared.configuration.AwsClientFactory;
import java.util.List;
import java.util.stream.Stream;
import software.amazon.awssdk.services.athena.AthenaClient;
import software.amazon.awssdk.services.athena.model.Datum;
import software.amazon.awssdk.services.athena.model.QueryExecutionState;
import software.amazon.awssdk.services.lambda.LambdaClient;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.S3Object;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.Message;

final class DeployedLake {

  static final String PREFIX = System.getenv("LAKE_PREFIX");
  private static final String BUCKET = System.getenv("BUCKET_DATALAKE");
  private static final SqsClient QUEUES = AwsClientFactory.create(SqsClient.builder());
  private static final S3Client S3 = AwsClientFactory.create(S3Client.builder());
  private static final AthenaClient ATHENA = AwsClientFactory.create(AthenaClient.builder());

  private DeployedLake() {}

  static void stopTakingMessages() {
    LambdaClient lambda = AwsClientFactory.create(LambdaClient.builder());
    lambda.listEventSourceMappings(request -> {}).eventSourceMappings().stream()
        .filter(mapping -> mapping.functionArn().contains(PREFIX))
        .forEach(
            mapping ->
                lambda.updateEventSourceMapping(
                    request -> request.uuid(mapping.uuid()).enabled(false)));
  }

  static void send(String queue, String body) {
    String url = QUEUES.getQueueUrl(request -> request.queueName(PREFIX + "-" + queue)).queueUrl();
    QUEUES.sendMessage(request -> request.queueUrl(url).messageBody(body));
  }

  static void consume(String queue, RequestHandler<SQSEvent, SQSBatchResponse> handler) {
    assertEquals(0, failuresOf(queue, handler));
  }

  static long failuresOf(String queue, RequestHandler<SQSEvent, SQSBatchResponse> handler) {
    String url = QUEUES.getQueueUrl(request -> request.queueName(PREFIX + "-" + queue)).queueUrl();
    List<Message> messages = receive(url);
    assertTrue(!messages.isEmpty(), () -> "no messages arrived at " + queue);
    long failures = 0;
    while (!messages.isEmpty()) {
      SQSEvent batch = SampleSqsEvent.of(messages.stream().map(DeployedLake::toLambda).toList());
      failures += handler.handleRequest(batch, null).getBatchItemFailures().size();
      messages.forEach(
          message ->
              QUEUES.deleteMessage(
                  request -> request.queueUrl(url).receiptHandle(message.receiptHandle())));
      messages = receive(url);
    }
    return failures;
  }

  private static List<Message> receive(String url) {
    return QUEUES
        .receiveMessage(
            request -> request.queueUrl(url).maxNumberOfMessages(10).waitTimeSeconds(5))
        .messages();
  }

  private static SQSMessage toLambda(Message message) {
    return SampleSqsEvent.message(message.messageId(), message.body());
  }

  static long linesIn(String prefix, String... texts) {
    return S3
        .listObjectsV2Paginator(request -> request.bucket(BUCKET).prefix(prefix))
        .contents()
        .stream()
        .map(S3Object::key)
        .flatMap(
            key ->
                S3.getObjectAsBytes(request -> request.bucket(BUCKET).key(key))
                    .asUtf8String()
                    .lines())
        .filter(line -> Stream.of(texts).anyMatch(line::contains))
        .count();
  }

  static List<List<String>> query(String sql) throws InterruptedException {
    String id =
        ATHENA
            .startQueryExecution(
                request ->
                    request
                        .workGroup(System.getenv("ATHENA_WORKGROUP"))
                        .queryExecutionContext(
                            context -> context.database(System.getenv("LAKE_DATABASE")))
                        .queryString(sql))
            .queryExecutionId();
    QueryExecutionState state = QueryExecutionState.QUEUED;
    while (state == QueryExecutionState.QUEUED || state == QueryExecutionState.RUNNING) {
      Thread.sleep(500);
      state =
          ATHENA
              .getQueryExecution(request -> request.queryExecutionId(id))
              .queryExecution()
              .status()
              .state();
    }
    assertEquals(QueryExecutionState.SUCCEEDED, state);
    return ATHENA.getQueryResults(request -> request.queryExecutionId(id)).resultSet().rows()
        .stream()
        .skip(1)
        .map(row -> row.data().stream().map(DeployedLake::text).toList())
        .toList();
  }

  private static String text(Datum value) {
    return value.varCharValue() == null ? "" : value.varCharValue();
  }
}
