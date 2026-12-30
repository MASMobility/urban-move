package com.urbanmove.datamarts.shared.configuration;

import com.urbanmove.datamarts.shared.adapters.out.DynamoDbItemWriter;
import com.urbanmove.shared.configuration.AwsClientFactory;
import com.urbanmove.shared.configuration.LambdaConfiguration;
import java.time.Duration;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

public record ItemWriterFactory(LambdaConfiguration configuration, DynamoDbClient dynamoDb) {

  private static final Duration RETRY_PAUSE = Duration.ofSeconds(1);

  public static ItemWriterFactory of(LambdaConfiguration configuration) {
    return new ItemWriterFactory(
        configuration, AwsClientFactory.create(DynamoDbClient.builder()));
  }

  public DynamoDbItemWriter writerOf(String tableVariable) {
    return new DynamoDbItemWriter(dynamoDb, configuration.required(tableVariable), RETRY_PAUSE);
  }
}
