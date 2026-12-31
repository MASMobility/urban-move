package com.urbanmove.identity.domain.model;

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

  public boolean canBeAssigned() {
    return this != ADMIN;
  }

  public String group() {
    return name().toLowerCase(Locale.ROOT);
  }
}
