package com.urbanmove.datalake.shared.configuration;

import com.urbanmove.datalake.shared.adapters.out.AthenaCuratedDayWriter;
import com.urbanmove.datalake.shared.adapters.out.CurateDayQuery;
import com.urbanmove.datalake.shared.adapters.out.GlueCuratedCatalog;
import com.urbanmove.datalake.shared.adapters.out.LakeAddress;
import com.urbanmove.datalake.shared.adapters.out.LambdaMartRefresher;
import com.urbanmove.datalake.shared.application.DayRebuilder;
import com.urbanmove.datalake.shared.application.LakeEventCurator;
import com.urbanmove.datalake.shared.application.ReplacedRunCleaner;
import com.urbanmove.datalake.shared.application.TrafficOrTimeRebuildPolicy;
import com.urbanmove.datalake.shared.application.TrustedEventCounter;
import com.urbanmove.datalake.shared.domain.model.CuratedDataset;
import com.urbanmove.datalake.shared.domain.rules.RebuildThreshold;
import com.urbanmove.datalake.shared.ports.in.EventCurator;
import com.urbanmove.datalake.shared.ports.out.CuratedCatalog;
import com.urbanmove.datalake.shared.ports.out.CuratedDayWriter;
import com.urbanmove.datalake.shared.ports.out.MartRefresher;
import com.urbanmove.shared.adapters.ResourceReader;
import com.urbanmove.shared.adapters.out.AthenaQueryRunner;
import com.urbanmove.shared.adapters.out.GluePartitionedTable;
import com.urbanmove.shared.adapters.out.LambdaActivityLog;
import com.urbanmove.shared.configuration.AwsClientFactory;
import com.urbanmove.shared.configuration.LambdaConfiguration;
import com.urbanmove.shared.domain.rules.RunRetention;
import com.urbanmove.shared.ports.out.ObjectStore;
import java.time.Clock;
import java.time.Duration;
import software.amazon.awssdk.services.athena.AthenaClient;
import software.amazon.awssdk.services.glue.GlueClient;
import software.amazon.awssdk.services.lambda.LambdaClient;

public record EventCuratorFactory(
    LambdaConfiguration configuration, CuratedDataset dataset, ObjectStore lake, Clock clock) {

  private static final Duration ATHENA_POLL_INTERVAL = Duration.ofSeconds(1);
  private static final Duration TIME_FOR_OPEN_QUERIES_TO_FINISH = Duration.ofHours(1);

  public static EventCuratorFactory curating(CuratedDataset dataset) {
    LambdaConfiguration configuration = LambdaConfiguration.fromEnvironment();
    ObjectStore lake = LakeStoreFactory.create(configuration);
    return new EventCuratorFactory(configuration, dataset, lake, Clock.systemUTC());
  }

  public EventCurator curator() {
    return curatorWith(new TrustedEventCounter(lake, dataset), catalog());
  }

  private EventCurator curatorWith(TrustedEventCounter trusted, CuratedCatalog catalog) {
    return new LakeEventCurator(
        new TrafficOrTimeRebuildPolicy(trusted, catalog, threshold(), clock),
        new DayRebuilder(trusted, dayWriter(), catalog, clock),
        martRefresher(),
        cleaner(catalog),
        new LambdaActivityLog(),
        clock);
  }

  private CuratedCatalog catalog() {
    GlueClient glue = AwsClientFactory.create(GlueClient.builder());
    return new GlueCuratedCatalog(
        new GluePartitionedTable(glue, database(), "curated_" + dataset.folder()), address());
  }

  private RebuildThreshold threshold() {
    return new RebuildThreshold(
        configuration.requiredNumber("CURATE_MIN_NEW_EVENTS"),
        Duration.ofMinutes(configuration.requiredNumber("CURATE_MAX_AGE_MINUTES")));
  }

  private CuratedDayWriter dayWriter() {
    CurateDayQuery query = new CurateDayQuery(ResourceReader.read(template()), database());
    return new AthenaCuratedDayWriter(queryRunner(), query, address());
  }

  private String template() {
    return "/curate-" + dataset.folder() + ".sql";
  }

  private AthenaQueryRunner queryRunner() {
    AthenaClient athena = AwsClientFactory.create(AthenaClient.builder());
    return new AthenaQueryRunner(
        athena, configuration.required("ATHENA_WORKGROUP"), ATHENA_POLL_INTERVAL);
  }

  private MartRefresher martRefresher() {
    return new LambdaMartRefresher(
        AwsClientFactory.create(LambdaClient.builder()),
        configuration.allStartingWith("FUNCTION_BUILD_"),
        new LambdaActivityLog());
  }

  private ReplacedRunCleaner cleaner(CuratedCatalog catalog) {
    RunRetention retention = new RunRetention(TIME_FOR_OPEN_QUERIES_TO_FINISH);
    return new ReplacedRunCleaner(lake, lake, dataset, catalog, retention, clock);
  }

  private String database() {
    return configuration.required("LAKE_DATABASE");
  }

  private LakeAddress address() {
    return new LakeAddress(configuration.required("BUCKET_DATALAKE"), dataset);
  }
}
