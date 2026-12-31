package com.urbanmove.datamarts.rides.configuration;

import com.urbanmove.datamarts.rides.adapters.out.AthenaRideReader;
import com.urbanmove.datamarts.rides.adapters.out.NeptuneRideGraph;
import com.urbanmove.datamarts.rides.application.RideMartBuilder;
import com.urbanmove.datamarts.shared.configuration.AthenaFactory;
import com.urbanmove.datamarts.shared.ports.in.MartBuilder;
import com.urbanmove.shared.configuration.AwsClientFactory;
import com.urbanmove.shared.configuration.LambdaConfiguration;
import java.net.URI;
import software.amazon.awssdk.services.neptunedata.NeptunedataClient;

public record RideMartFactory(LambdaConfiguration configuration) {

  public static RideMartFactory fromEnvironment() {
    return new RideMartFactory(LambdaConfiguration.fromEnvironment());
  }

  public MartBuilder builder() {
    return new RideMartBuilder(
        new AthenaRideReader(AthenaFactory.of(configuration).lakeReader()),
        new NeptuneRideGraph(neptune()));
  }

  private NeptunedataClient neptune() {
    URI endpoint = URI.create("https://" + configuration.required("NEPTUNE_ENDPOINT"));
    return AwsClientFactory.create(NeptunedataClient.builder().endpointOverride(endpoint));
  }
}
