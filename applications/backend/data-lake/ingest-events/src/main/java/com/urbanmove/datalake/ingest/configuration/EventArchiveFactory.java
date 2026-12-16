package com.urbanmove.datalake.ingest.configuration;

import com.urbanmove.datalake.ingest.application.RawEventArchive;
import com.urbanmove.datalake.ingest.ports.in.EventArchive;
import com.urbanmove.datalake.shared.configuration.LakeStoreFactory;
import com.urbanmove.shared.adapters.out.LambdaActivityLog;
import com.urbanmove.shared.configuration.LambdaConfiguration;
import com.urbanmove.shared.ports.out.ActivityLog;
import com.urbanmove.shared.ports.out.ObjectStore;

public record EventArchiveFactory(ObjectStore lake, ActivityLog log) {

  public static EventArchiveFactory fromEnvironment() {
    ObjectStore lake = LakeStoreFactory.create(LambdaConfiguration.fromEnvironment());
    return new EventArchiveFactory(lake, new LambdaActivityLog());
  }

  public EventArchive archive() {
    return new RawEventArchive(lake, log);
  }
}
