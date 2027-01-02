package com.urbanmove.datamarts.relocation.ports.out;

import com.urbanmove.datamarts.relocation.domain.model.RelocationOrder;
import java.util.List;

public interface RelocationOrderReader {

  List<RelocationOrder> everyOrder();
}
