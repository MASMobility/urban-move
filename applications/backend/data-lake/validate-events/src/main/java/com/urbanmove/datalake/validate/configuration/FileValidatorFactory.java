package com.urbanmove.datalake.validate.configuration;

import com.urbanmove.datalake.shared.configuration.LakeStoreFactory;
import com.urbanmove.datalake.validate.adapters.out.JsonLinesCheckedEventWriter;
import com.urbanmove.datalake.validate.adapters.out.SchemaEventChecker;
import com.urbanmove.datalake.validate.application.RawFileValidator;
import com.urbanmove.datalake.validate.domain.rules.OccurrenceLimit;
import com.urbanmove.datalake.validate.ports.in.FileValidator;
import com.urbanmove.datalake.validate.ports.out.EventChecker;
import com.urbanmove.shared.adapters.out.LambdaActivityLog;
import com.urbanmove.shared.configuration.LambdaConfiguration;
import com.urbanmove.shared.ports.out.ActivityLog;
import com.urbanmove.shared.ports.out.ObjectStore;
import java.time.Duration;

public record FileValidatorFactory(ObjectStore lake, EventChecker checker, ActivityLog log) {

  private static final Duration ALLOWED_CLOCK_DIFFERENCE = Duration.ofMinutes(5);

  public static FileValidatorFactory fromEnvironment() {
    ObjectStore lake = LakeStoreFactory.create(LambdaConfiguration.fromEnvironment());
    return new FileValidatorFactory(lake, SchemaEventChecker.load(), new LambdaActivityLog());
  }

  public FileValidator validator() {
    OccurrenceLimit limit = new OccurrenceLimit(ALLOWED_CLOCK_DIFFERENCE);
    return new RawFileValidator(lake, checker, limit, new JsonLinesCheckedEventWriter(lake), log);
  }
}
