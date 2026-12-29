package com.urbanmove.shared.ports.out;

import java.util.List;

public interface ObjectRemover {

  void delete(List<String> keys);
}
