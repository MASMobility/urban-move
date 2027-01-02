package com.urbanmove.datamarts.maintenance.configuration;

import com.urbanmove.datamarts.maintenance.adapters.out.AthenaMaintenanceOrderReader;
import com.urbanmove.datamarts.maintenance.adapters.out.JsonMaintenanceOrderWriter;
import com.urbanmove.datamarts.maintenance.application.MaintenanceMartBuilder;
import com.urbanmove.datamarts.shared.configuration.OrdersMartFactory;
import com.urbanmove.datamarts.shared.ports.in.MartBuilder;

public record MaintenanceMartFactory(OrdersMartFactory orders) {

  public static MaintenanceMartFactory fromEnvironment() {
    return new MaintenanceMartFactory(OrdersMartFactory.fromEnvironment());
  }

  public MartBuilder builder() {
    return new MaintenanceMartBuilder(
        new AthenaMaintenanceOrderReader(orders.lakeReader()),
        new JsonMaintenanceOrderWriter(orders.rowWriter()),
        orders.jsonConverter(),
        orders.lakeWriter(),
        orders.tableReplacer());
  }
}
