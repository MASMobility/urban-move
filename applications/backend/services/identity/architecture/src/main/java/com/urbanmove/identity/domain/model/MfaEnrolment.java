package com.urbanmove.identity.domain.model;

public record MfaEnrolment(String secretCode, String session) {

  private static final String OTPAUTH_URI = "otpauth://totp/%1$s?secret=%2$s&issuer=%1$s";
  private static final String ISSUER = "UrbanMove";

  public String otpauthUri() {
    return OTPAUTH_URI.formatted(ISSUER, secretCode);
  }
}
