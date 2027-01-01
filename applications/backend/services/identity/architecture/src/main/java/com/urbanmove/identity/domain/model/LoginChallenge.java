package com.urbanmove.identity.domain.model;

public record LoginChallenge(LoginStep challenge, String session) {}
