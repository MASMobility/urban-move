package com.urbanmove.datamarts.zones.ports.out;

import com.urbanmove.datamarts.zones.domain.model.ZoneChange;

public interface ZoneStore {

  void applyUnlessOlder(ZoneChange change);
}
