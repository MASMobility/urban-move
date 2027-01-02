package com.urbanmove.datalake.shared.ports.out;

import com.urbanmove.datalake.shared.domain.model.CurationRun;
import java.time.LocalDate;
import java.util.Optional;

public interface CuratedCatalog {

  Optional<CurationRun> find(LocalDate day);

  void publish(LocalDate day, CurationRun run);
}
