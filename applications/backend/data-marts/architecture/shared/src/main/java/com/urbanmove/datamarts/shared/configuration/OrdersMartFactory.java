package com.urbanmove.datamarts.shared.configuration;

import com.urbanmove.datamarts.shared.adapters.out.AthenaMartTableWriter;
import com.urbanmove.datamarts.shared.adapters.out.GlueMartTableCatalog;
import com.urbanmove.datamarts.shared.adapters.out.MartTableAddress;
import com.urbanmove.datamarts.shared.application.OrdersMartBuilder;
import com.urbanmove.datamarts.shared.domain.model.MartTable;
import com.urbanmove.datamarts.shared.ports.in.MartBuilder;
import com.urbanmove.datamarts.shared.ports.out.MartTableCatalog;
import com.urbanmove.datamarts.shared.ports.out.MartTableWriter;
import com.urbanmove.shared.adapters.out.S3ObjectStore;
import com.urbanmove.shared.configuration.AwsClientFactory;
import com.urbanmove.shared.configuration.LambdaConfiguration;
import com.urbanmove.shared.domain.rules.RunRetention;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import software.amazon.awssdk.services.glue.GlueClient;
import software.amazon.awssdk.services.s3.S3Client;

public record OrdersMartFactory(LambdaConfiguration configuration, MartTableAddress address) {

  private static final Duration TIME_FOR_OPEN_QUERIES_TO_FINISH = Duration.ofHours(1);

  public static OrdersMartFactory fromEnvironment() {
    LambdaConfiguration configuration = LambdaConfiguration.fromEnvironment();
    return new OrdersMartFactory(
        configuration, new MartTableAddress(configuration.required("BUCKET_ORDERS")));
  }

  public MartBuilder builderOf(MartTable... tables) {
    return new OrdersMartBuilder(
        List.of(tables),
        writer(),
        catalog(),
        new S3ObjectStore(AwsClientFactory.create(S3Client.builder()), address.bucket()),
        new RunRetention(TIME_FOR_OPEN_QUERIES_TO_FINISH),
        Clock.systemUTC());
  }

  private MartTableWriter writer() {
    return new AthenaMartTableWriter(
        AthenaFactory.of(configuration).queryRunner(),
        configuration.required("LAKE_DATABASE"),
        address);
  }

  private MartTableCatalog catalog() {
    return new GlueMartTableCatalog(
        AwsClientFactory.create(GlueClient.builder()),
        configuration.required("ORDERS_DATABASE"),
        address);
  }
}
