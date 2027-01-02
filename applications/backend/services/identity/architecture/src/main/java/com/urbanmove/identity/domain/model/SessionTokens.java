package com.urbanmove.identity.domain.model;

import java.util.Optional;

public record SessionTokens(
    String accessToken, String idToken, Optional<String> refreshToken, int expiresIn) {}
