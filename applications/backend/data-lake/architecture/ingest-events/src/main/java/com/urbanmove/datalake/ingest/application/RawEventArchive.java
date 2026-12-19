package com.urbanmove.datalake.ingest.application;

import com.urbanmove.datalake.ingest.domain.model.ArrivedEvent;
import com.urbanmove.datalake.ingest.domain.model.RawEventFile;
import com.urbanmove.datalake.ingest.ports.in.EventArchive;
import com.urbanmove.shared.application.BatchOutcome;
import com.urbanmove.shared.ports.out.ActivityLog;
import com.urbanmove.shared.ports.out.ObjectWriter;
import java.util.List;

public record RawEventArchive(ObjectWriter lake, ActivityLog log) implements EventArchive {

  @Override
  public List<String> store(List<ArrivedEvent> events) {
    List<RawEventFile> stored = BatchOutcome.ofEach(RawEventFile.groupedFrom(events), this::write, log)
                                            .results();
    return stored.stream().flatMap(RawEventFile::deliveryIds).toList();
  }

  private RawEventFile write(RawEventFile file) {
    lake.write(file.key(), file.content());
    return file;
  }
}
