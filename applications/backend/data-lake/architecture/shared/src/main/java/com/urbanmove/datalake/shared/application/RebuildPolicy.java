package com.urbanmove.datalake.shared.application;

import java.time.LocalDate;

public interface RebuildPolicy {

  boolean isDue(LocalDate day);
}
