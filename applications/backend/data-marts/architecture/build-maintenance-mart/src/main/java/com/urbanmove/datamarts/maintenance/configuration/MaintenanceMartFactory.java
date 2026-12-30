package com.urbanmove.datamarts.maintenance.configuration;

import com.urbanmove.datamarts.shared.configuration.OrdersMartFactory;
import com.urbanmove.datamarts.shared.domain.model.MartTable;
import com.urbanmove.datamarts.shared.ports.in.MartBuilder;

public record MaintenanceMartFactory(OrdersMartFactory orders) {

  private static final String MART = "maintenance";

  public static MaintenanceMartFactory fromEnvironment() {
    return new MaintenanceMartFactory(OrdersMartFactory.fromEnvironment());
  }

  public MartBuilder builder() {
    return orders.builderOf(
        new MartTable(MART, "maintenance_orders"), new MartTable(MART, "incidents"));
  }
}
