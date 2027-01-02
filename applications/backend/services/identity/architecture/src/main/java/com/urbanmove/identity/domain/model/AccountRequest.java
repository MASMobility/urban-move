package com.urbanmove.identity.domain.model;

import java.util.Optional;

public record AccountRequest(String email, String password, String name, Optional<String> phone) {

  @Override
  public String toString() {
    return "Request for a new account";
  }
}
