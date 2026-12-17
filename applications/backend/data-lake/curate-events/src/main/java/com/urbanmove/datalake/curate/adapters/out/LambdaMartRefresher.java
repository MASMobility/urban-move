package com.urbanmove.datalake.curate.adapters.out;

import com.urbanmove.datalake.curate.ports.out.MartRefresher;
import com.urbanmove.shared.adapters.JsonSerializer;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.lambda.LambdaClient;
import software.amazon.awssdk.services.lambda.model.InvocationType;

public record LambdaMartRefresher(LambdaClient lambda, String functionArn)
    implements MartRefresher {

  @Override
  public void refresh(List<LocalDate> days) {
    lambda.invoke(
        request ->
            request
                .functionName(functionArn)
                .invocationType(InvocationType.EVENT)
                .payload(payloadWith(days)));
  }

  private static SdkBytes payloadWith(List<LocalDate> days) {
    List<String> names = days.stream().map(LocalDate::toString).toList();
    return SdkBytes.fromUtf8String(JsonSerializer.write(Map.of("days", names)));
  }
}
