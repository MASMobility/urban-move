package com.urbanmove.datamarts.shared.ports.in;

import java.time.LocalDate;
import java.util.List;

public interface MartBuilder {

  void build(List<LocalDate> changedDays);
}
