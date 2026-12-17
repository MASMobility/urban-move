package com.urbanmove.datalake.curate.application;

import java.time.LocalDate;

public interface RebuildPolicy {

  boolean isDue(LocalDate day);
}
