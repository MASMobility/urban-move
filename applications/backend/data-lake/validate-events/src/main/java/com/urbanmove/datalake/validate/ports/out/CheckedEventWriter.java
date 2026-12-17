package com.urbanmove.datalake.validate.ports.out;

import com.urbanmove.datalake.shared.domain.model.EventFile;
import com.urbanmove.datalake.validate.domain.model.RejectedCheckedEvent;
import com.urbanmove.datalake.validate.domain.model.TrustedCheckedEvent;
import java.util.List;

public interface CheckedEventWriter {

  void writeTrusted(EventFile file, List<TrustedCheckedEvent> events);

  void writeRejected(EventFile file, List<RejectedCheckedEvent> events);
}
