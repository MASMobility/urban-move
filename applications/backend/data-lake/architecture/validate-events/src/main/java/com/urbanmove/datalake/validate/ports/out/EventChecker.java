package com.urbanmove.datalake.validate.ports.out;

import com.urbanmove.datalake.validate.domain.model.CheckedEvent;

public interface EventChecker {

  CheckedEvent check(String line);
}
