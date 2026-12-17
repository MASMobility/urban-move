package com.urbanmove.datalake.validate.adapters.out;

import com.urbanmove.datalake.validate.domain.model.RejectedCheckedEvent;
import java.util.List;

record RejectedEventRow(List<String> problems, String event) {

  static RejectedEventRow of(RejectedCheckedEvent rejected) {
    return new RejectedEventRow(rejected.problems(), rejected.line());
  }
}
