package com.urbanmove.identity.domain.model;

public record MfaAnswer(String email, String session, String code) {}
