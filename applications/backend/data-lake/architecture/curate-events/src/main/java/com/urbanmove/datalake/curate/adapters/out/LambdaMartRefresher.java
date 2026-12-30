package com.urbanmove.datalake.curate.adapters.out;

import com.urbanmove.datalake.curate.ports.out.MartRefresher;
import com.urbanmove.shared.adapters.JsonSerializer;
import com.urbanmove.shared.application.BatchOutcome;
import com.urbanmove.shared.ports.out.ActivityLog;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.lambda.LambdaClient;
import software.amazon.awssdk.services.lambda.model.InvocationType;
import software.amazon.awssdk.services.lambda.model.ResourceNotFoundException;

public record LambdaMartRefresher(LambdaClient lambda, List<String> builders, ActivityLog log)
    implements MartRefresher {

  @Override
  public void refresh(List<LocalDate> days) {
    SdkBytes payload = payloadWith(days);
    BatchOutcome.ofEach(builders, builder -> start(builder, payload), log).resultsOrThrow();
  }

  private String start(String builder, SdkBytes payload) {
    try {
      invoke(builder, payload);
    } catch (ResourceNotFoundException e) {
      log.warn("%s is not deployed, so its mart is not built".formatted(builder));
    }
    return builder;
  }

  private void invoke(String builder, SdkBytes payload) {
    lambda.invoke(
        request ->
            request
                .functionName(builder)
                .invocationType(InvocationType.EVENT)
                .payload(payload));
  }

  private static SdkBytes payloadWith(List<LocalDate> days) {
    List<String> names = days.stream().map(LocalDate::toString).toList();
    return SdkBytes.fromUtf8String(JsonSerializer.write(Map.of("days", names)));
  }
}
