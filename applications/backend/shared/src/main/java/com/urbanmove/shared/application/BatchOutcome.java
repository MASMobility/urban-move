package com.urbanmove.shared.application;

import com.urbanmove.shared.ports.out.ActivityLog;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;

public record BatchOutcome<T>(List<T> results, List<RuntimeException> failures) {

  public static <I, T> BatchOutcome<T> ofEach(
      List<I> items, Function<I, T> step, ActivityLog log) {
    return ofEachOptional(items, step.andThen(Optional::of), log);
  }

  public static <I, T> BatchOutcome<T> ofEachOptional(
      List<I> items, Function<I, Optional<T>> step, ActivityLog log) {
    return items.stream()
        .map(item -> attempt(item, step, log))
        .reduce(new BatchOutcome<>(List.of(), List.of()), BatchOutcome::and);
  }

  public BatchOutcome<T> and(BatchOutcome<T> other) {
    return new BatchOutcome<>(join(results, other.results), join(failures, other.failures));
  }

  public List<T> resultsOrThrow() {
    return Optional.of(results).filter(any -> failures.isEmpty()).orElseThrow(this::allFailures);
  }

  private static <I, T> BatchOutcome<T> attempt(
      I item, Function<I, Optional<T>> step, ActivityLog log) {
    try {
      return new BatchOutcome<>(step.apply(item).stream().toList(), List.of());
    } catch (RuntimeException failure) {
      log.error("%s failed: %s".formatted(item, failure));
      return new BatchOutcome<>(List.of(), List.of(failure));
    }
  }

  private static <E> List<E> join(List<E> first, List<E> second) {
    return Stream.concat(first.stream(), second.stream()).toList();
  }

  private IllegalStateException allFailures() {
    IllegalStateException all = new IllegalStateException(failures.size() + " steps failed");
    failures.forEach(all::addSuppressed);
    return all;
  }
}
