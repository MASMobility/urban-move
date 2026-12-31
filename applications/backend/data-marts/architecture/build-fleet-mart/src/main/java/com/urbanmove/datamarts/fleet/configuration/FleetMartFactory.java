package com.urbanmove.datamarts.fleet.configuration;

import com.urbanmove.datamarts.fleet.adapters.out.AthenaFleetEventReader;
import com.urbanmove.datamarts.fleet.adapters.out.AuroraConnection;
import com.urbanmove.datamarts.fleet.adapters.out.AuroraDatabase;
import com.urbanmove.datamarts.fleet.adapters.out.AuroraFleetDayStore;
import com.urbanmove.datamarts.fleet.application.FleetMartBuilder;
import com.urbanmove.datamarts.shared.configuration.AthenaFactory;
import com.urbanmove.datamarts.shared.ports.in.MartBuilder;
import com.urbanmove.shared.configuration.AwsClientFactory;
import com.urbanmove.shared.configuration.LambdaConfiguration;
import java.time.Clock;
import java.time.Duration;
import software.amazon.awssdk.retries.api.BackoffStrategy;
import software.amazon.awssdk.services.rdsdata.RdsDataClient;
import software.amazon.awssdk.services.rdsdata.model.DatabaseResumingException;

public record FleetMartFactory(LambdaConfiguration configuration) {

  private static final int ATTEMPTS_WHILE_AURORA_WAKES_UP = 12;
  private static final Duration PAUSE_WHILE_AURORA_WAKES_UP = Duration.ofSeconds(5);

  public static FleetMartFactory fromEnvironment() {
    return new FleetMartFactory(LambdaConfiguration.fromEnvironment());
  }

  public MartBuilder builder() {
    return new FleetMartBuilder(
        new AthenaFleetEventReader(AthenaFactory.of(configuration).lakeReader()),
        new AuroraFleetDayStore(new AuroraDatabase(dataApi(), connection())),
        Clock.systemUTC());
  }

  private AuroraConnection connection() {
    return new AuroraConnection(
        configuration.required("AURORA_CLUSTER_ARN"),
        configuration.required("AURORA_SECRET_ARN"),
        configuration.required("AURORA_DATABASE"));
  }

  private static RdsDataClient dataApi() {
    return AwsClientFactory.create(
        RdsDataClient.builder()
            .overrideConfiguration(
                client ->
                    client.retryStrategy(
                        retry ->
                            retry
                                .retryOnException(DatabaseResumingException.class)
                                .maxAttempts(ATTEMPTS_WHILE_AURORA_WAKES_UP)
                                .backoffStrategy(
                                    BackoffStrategy.fixedDelay(PAUSE_WHILE_AURORA_WAKES_UP)))));
  }
}
