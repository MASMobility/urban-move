package com.urbanmove.datalake.validate.domain.model;

public sealed interface CheckedEvent permits TrustedCheckedEvent, RejectedCheckedEvent {}
