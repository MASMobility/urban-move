package com.urbanmove.datamarts.fleet.adapters.out;

public record AuroraConnection(String clusterArn, String secretArn, String database) {}
