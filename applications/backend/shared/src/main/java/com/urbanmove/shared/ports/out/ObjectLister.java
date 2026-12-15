package com.urbanmove.shared.ports.out;

import java.util.List;

public interface ObjectLister {

  List<String> list(String prefix);
}
