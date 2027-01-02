package com.urbanmove.datamarts.shared.configuration;

import com.urbanmove.datamarts.shared.adapters.out.AthenaLakeReader;
import com.urbanmove.datamarts.shared.adapters.out.AthenaMartTableWriter;
import com.urbanmove.datamarts.shared.adapters.out.GlueMartTableCatalog;
import com.urbanmove.datamarts.shared.adapters.out.JsonRowWriter;
import com.urbanmove.datamarts.shared.adapters.out.MartTableAddress;
import com.urbanmove.datamarts.shared.application.MartTableReplacer;
import com.urbanmove.datamarts.shared.ports.out.MartTableCatalog;
import com.urbanmove.datamarts.shared.ports.out.MartTableWriter;
import com.urbanmove.shared.adapters.out.S3ObjectStore;
import com.urbanmove.shared.configuration.AwsClientFactory;
import com.urbanmove.shared.configuration.LambdaConfiguration;
import com.urbanmove.shared.domain.rules.RunRetention;
import com.urbanmove.shared.ports.out.ObjectStore;
import java.time.Clock;
import java.time.Duration;
import software.amazon.awssdk.services.glue.GlueClient;
import software.amazon.awssdk.services.s3.S3Client;

public record OrdersMartFactory(
    LambdaConfiguration configuration, AthenaFactory athena, ObjectStore files) {

  private static final Duration TIME_FOR_OPEN_QUERIES_TO_FINISH = Duration.ofHours(1);

  public static OrdersMartFactory fromEnvironment() {
    LambdaConfiguration configuration = LambdaConfiguration.fromEnvironment();
    S3Client s3 = AwsClientFactory.create(S3Client.builder());
    return new OrdersMartFactory(
        configuration,
        AthenaFactory.of(configuration),
        new S3ObjectStore(s3, configuration.required("BUCKET_ORDERS")));
  }

  public AthenaLakeReader lakeReader() {
    return athena.lakeReader();
  }

  public JsonRowWriter rowWriter() {
    return new JsonRowWriter(files);
  }

  public MartTableWriter lakeWriter() {
    return writerFrom("LAKE_DATABASE");
  }

  public MartTableWriter jsonConverter() {
    return writerFrom("ORDERS_DATABASE");
  }

  public MartTableReplacer tableReplacer() {
    return new MartTableReplacer(
        catalog(), files, new RunRetention(TIME_FOR_OPEN_QUERIES_TO_FINISH), Clock.systemUTC());
  }

  private MartTableWriter writerFrom(String database) {
    return new AthenaMartTableWriter(
        athena.queryRunner(), configuration.required(database), address());
  }

  private MartTableCatalog catalog() {
    return new GlueMartTableCatalog(
        AwsClientFactory.create(GlueClient.builder()),
        configuration.required("ORDERS_DATABASE"),
        address());
  }

  private MartTableAddress address() {
    return new MartTableAddress(configuration.required("BUCKET_ORDERS"));
  }
}
