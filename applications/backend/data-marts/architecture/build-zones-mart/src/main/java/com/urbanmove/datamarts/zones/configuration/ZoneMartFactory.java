package com.urbanmove.datamarts.zones.configuration;

import com.urbanmove.datamarts.shared.configuration.AthenaFactory;
import com.urbanmove.datamarts.shared.ports.in.MartBuilder;
import com.urbanmove.datamarts.zones.adapters.out.AthenaZoneChangeReader;
import com.urbanmove.datamarts.zones.adapters.out.DynamoDbZoneStore;
import com.urbanmove.datamarts.zones.application.ZoneMartBuilder;
import com.urbanmove.shared.configuration.AwsClientFactory;
import com.urbanmove.shared.configuration.LambdaConfiguration;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

public record ZoneMartFactory(LambdaConfiguration configuration) {

  public static ZoneMartFactory fromEnvironment() {
    return new ZoneMartFactory(LambdaConfiguration.fromEnvironment());
  }

  public MartBuilder builder() {
    return new ZoneMartBuilder(
        new AthenaZoneChangeReader(AthenaFactory.of(configuration).lakeReader()),
        new DynamoDbZoneStore(
            AwsClientFactory.create(DynamoDbClient.builder()),
            configuration.required("TABLE_ZONES_MART")));
  }
}
