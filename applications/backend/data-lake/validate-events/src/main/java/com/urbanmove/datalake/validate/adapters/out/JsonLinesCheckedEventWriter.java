package com.urbanmove.datalake.validate.adapters.out;

import com.urbanmove.datalake.shared.domain.model.EventFile;
import com.urbanmove.datalake.validate.domain.model.RejectedCheckedEvent;
import com.urbanmove.datalake.validate.domain.model.TrustedCheckedEvent;
import com.urbanmove.datalake.validate.ports.out.CheckedEventWriter;
import com.urbanmove.shared.adapters.JsonSerializer;
import com.urbanmove.shared.ports.out.ObjectWriter;
import java.util.List;

public record JsonLinesCheckedEventWriter(ObjectWriter lake) implements CheckedEventWriter {

  @Override
  public void writeTrusted(EventFile file, List<TrustedCheckedEvent> events) {
    write(file, events.stream().map(TrustedEventRow::of).toList());
  }

  @Override
  public void writeRejected(EventFile file, List<RejectedCheckedEvent> events) {
    write(file, events.stream().map(RejectedEventRow::of).toList());
  }

  private void write(EventFile file, List<?> rows) {
    lake.write(file.key(), JsonSerializer.writeLines(rows));
  }
}
