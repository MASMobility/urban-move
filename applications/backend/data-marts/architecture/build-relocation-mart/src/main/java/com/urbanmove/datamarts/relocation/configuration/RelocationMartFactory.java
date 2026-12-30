package com.urbanmove.datamarts.relocation.configuration;

import com.urbanmove.datamarts.shared.configuration.OrdersMartFactory;
import com.urbanmove.datamarts.shared.domain.model.MartTable;
import com.urbanmove.datamarts.shared.ports.in.MartBuilder;

public record RelocationMartFactory(OrdersMartFactory orders) {

  public static RelocationMartFactory fromEnvironment() {
    return new RelocationMartFactory(OrdersMartFactory.fromEnvironment());
  }

  public MartBuilder builder() {
    return orders.builderOf(new MartTable("relocation", "relocation_orders"));
  }
}
