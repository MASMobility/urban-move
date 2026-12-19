package com.urbanmove.datalake.curate.ports.out;

import com.urbanmove.datalake.curate.domain.model.CurationRun;
import java.time.LocalDate;
import java.util.Optional;

public interface CuratedCatalog {

  Optional<CurationRun> find(LocalDate day);

  void publish(LocalDate day, CurationRun run);
}
