package com.urbanmove.datalake.shared.ports.out;

import java.time.LocalDate;
import java.util.List;

public interface MartRefresher {

  void refresh(List<LocalDate> days);
}
