package com.urbanmove.datamarts.shared.configuration;

import com.urbanmove.datamarts.shared.adapters.out.AthenaLakeReader;
import com.urbanmove.shared.adapters.out.AthenaQueryRunner;
import com.urbanmove.shared.configuration.AwsClientFactory;
import com.urbanmove.shared.configuration.LambdaConfiguration;
import java.time.Duration;
import software.amazon.awssdk.services.athena.AthenaClient;

public record AthenaFactory(LambdaConfiguration configuration, AthenaClient athena) {

  private static final Duration POLL_INTERVAL = Duration.ofSeconds(1);

  public static AthenaFactory of(LambdaConfiguration configuration) {
    return new AthenaFactory(configuration, AwsClientFactory.create(AthenaClient.builder()));
  }

  public AthenaLakeReader lakeReader() {
    return new AthenaLakeReader(athena, queryRunner(), configuration.required("LAKE_DATABASE"));
  }

  public AthenaQueryRunner queryRunner() {
    return new AthenaQueryRunner(
        athena, configuration.required("ATHENA_WORKGROUP"), POLL_INTERVAL);
  }
}
