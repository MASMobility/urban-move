package com.urbanmove.identity.domain.model;

public record LoginCredentials(String email, String password) {

  @Override
  public String toString() {
    return "Login credentials";
  }
}
