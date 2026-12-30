package com.urbanmove.datamarts.zones.domain.model;

import java.util.List;

public record WeeklySchedule(List<String> days, String from, String to) {}
