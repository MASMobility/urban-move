package com.urbanmove.identity.domain.model;

public record PasswordChange(String userId, String currentPassword, String newPassword) {

  @Override
  public String toString() {
    return "Password change";
  }
}
