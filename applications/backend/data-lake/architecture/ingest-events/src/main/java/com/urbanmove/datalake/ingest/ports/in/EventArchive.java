package com.urbanmove.datalake.ingest.ports.in;

import com.urbanmove.datalake.ingest.domain.model.ArrivedEvent;
import java.util.List;

public interface EventArchive {

  List<String> store(List<ArrivedEvent> events);
}
