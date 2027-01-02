package com.urbanmove.identity.domain.model;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

public enum Role {
  USERS,
  STAFF,
  ADMIN;

  public static Optional<Role> named(String group) {
    return Stream.of(values()).filter(role -> role.group().equals(group)).findFirst();
  }

  public static Optional<Role> highestOf(List<String> groups) {
    return groups.stream()
        .map(Role::named)
        .flatMap(Optional::stream)
        .max(Comparator.naturalOrder());
  }

  public boolean canBeAssigned() {
    return this != ADMIN;
  }

  public String group() {
    return name().toLowerCase(Locale.ROOT);
  }
}
