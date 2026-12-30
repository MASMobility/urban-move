package com.urbanmove.shared.adapters.out;

import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

public final class BatchSplitter {

  private BatchSplitter() {}

  public static <T> Stream<List<T>> split(List<T> items, int size) {
    return IntStream.iterate(0, from -> from < items.size(), from -> from + size)
        .mapToObj(from -> items.subList(from, Math.min(from + size, items.size())));
  }
}
