package com.urbanmove.datalake.curate.configuration;

import com.urbanmove.datalake.curate.adapters.out.AthenaCuratedDayWriter;
import com.urbanmove.datalake.curate.adapters.out.CurateDayQuery;
import com.urbanmove.datalake.curate.adapters.out.GlueCuratedCatalog;
import com.urbanmove.datalake.curate.adapters.out.LakeAddress;
import com.urbanmove.datalake.curate.adapters.out.LambdaMartRefresher;
import com.urbanmove.datalake.curate.application.DayRebuilder;
import com.urbanmove.datalake.curate.application.LakeEventCurator;
import com.urbanmove.datalake.curate.application.RebuildPolicy;
import com.urbanmove.datalake.curate.application.ReplacedRunCleaner;
import com.urbanmove.datalake.curate.application.TrafficOrTimeRebuildPolicy;
import com.urbanmove.datalake.curate.application.TrustedEventCounter;
import com.urbanmove.datalake.curate.domain.rules.RebuildThreshold;
import com.urbanmove.datalake.curate.ports.in.EventCurator;
import com.urbanmove.datalake.curate.ports.out.CuratedCatalog;
import com.urbanmove.datalake.curate.ports.out.CuratedDayWriter;
import com.urbanmove.datalake.curate.ports.out.MartRefresher;
import com.urbanmove.datalake.shared.configuration.LakeStoreFactory;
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
    LambdaConfiguration configuration, ObjectStore lake, CuratedCatalog catalog, Clock clock) {

  private static final Duration ATHENA_POLL_INTERVAL = Duration.ofSeconds(1);
  private static final Duration TIME_FOR_OPEN_QUERIES_TO_FINISH = Duration.ofHours(1);

  public static EventCuratorFactory fromEnvironment() {
    LambdaConfiguration configuration = LambdaConfiguration.fromEnvironment();
    ObjectStore lake = LakeStoreFactory.create(configuration);
    return new EventCuratorFactory(
        configuration, lake, catalogOf(configuration), Clock.systemUTC());
  }

  public EventCurator curator() {
    return new LakeEventCurator(
        policy(), rebuilder(), martRefresher(), cleaner(), new LambdaActivityLog(), clock);
  }

  private RebuildPolicy policy() {
    return new TrafficOrTimeRebuildPolicy(
        new TrustedEventCounter(lake), catalog, threshold(), clock);
  }

  private DayRebuilder rebuilder() {
    return new DayRebuilder(new TrustedEventCounter(lake), dayWriter(), catalog, clock);
  }

  private ReplacedRunCleaner cleaner() {
    RunRetention retention = new RunRetention(TIME_FOR_OPEN_QUERIES_TO_FINISH);
    return new ReplacedRunCleaner(lake, lake, catalog, retention, clock);
  }

  private CuratedDayWriter dayWriter() {
    CurateDayQuery query = new CurateDayQuery(configuration.required("LAKE_DATABASE"));
    return new AthenaCuratedDayWriter(queryRunner(), query, addressOf(configuration));
  }

  private AthenaQueryRunner queryRunner() {
    AthenaClient athena = AwsClientFactory.create(AthenaClient.builder());
    return new AthenaQueryRunner(
        athena, configuration.required("ATHENA_WORKGROUP"), ATHENA_POLL_INTERVAL);
  }

  private RebuildThreshold threshold() {
    return new RebuildThreshold(
        configuration.requiredNumber("CURATE_MIN_NEW_EVENTS"),
        Duration.ofMinutes(configuration.requiredNumber("CURATE_MAX_AGE_MINUTES")));
  }

  private MartRefresher martRefresher() {
    return new LambdaMartRefresher(
        AwsClientFactory.create(LambdaClient.builder()),
        configuration.allStartingWith("FUNCTION_BUILD_"),
        new LambdaActivityLog());
  }

  private static CuratedCatalog catalogOf(LambdaConfiguration configuration) {
    return new GlueCuratedCatalog(curatedEvents(configuration), addressOf(configuration));
  }

  private static GluePartitionedTable curatedEvents(LambdaConfiguration configuration) {
    GlueClient glue = AwsClientFactory.create(GlueClient.builder());
    return new GluePartitionedTable(
        glue, configuration.required("LAKE_DATABASE"), "curated_events");
  }

  private static LakeAddress addressOf(LambdaConfiguration configuration) {
    return new LakeAddress(configuration.required("BUCKET_DATALAKE"));
  }
}
