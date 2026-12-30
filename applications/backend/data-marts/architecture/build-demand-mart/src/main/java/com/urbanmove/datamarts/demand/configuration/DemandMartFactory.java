package com.urbanmove.datamarts.demand.configuration;

import com.urbanmove.datamarts.demand.adapters.out.AthenaDemandReader;
import com.urbanmove.datamarts.demand.adapters.out.DynamoDbDemandStore;
import com.urbanmove.datamarts.demand.application.DemandMartBuilder;
import com.urbanmove.datamarts.shared.configuration.AthenaFactory;
import com.urbanmove.datamarts.shared.configuration.ItemWriterFactory;
import com.urbanmove.datamarts.shared.ports.in.MartBuilder;
import com.urbanmove.shared.configuration.LambdaConfiguration;

public record DemandMartFactory(AthenaFactory athena, ItemWriterFactory writers) {

  public static DemandMartFactory fromEnvironment() {
    LambdaConfiguration configuration = LambdaConfiguration.fromEnvironment();
    return new DemandMartFactory(
        AthenaFactory.of(configuration), ItemWriterFactory.of(configuration));
  }

  public MartBuilder builder() {
    return new DemandMartBuilder(
        new AthenaDemandReader(athena.lakeReader()),
        new DynamoDbDemandStore(writers.writerOf("TABLE_DEMAND_MART")));
  }
}
