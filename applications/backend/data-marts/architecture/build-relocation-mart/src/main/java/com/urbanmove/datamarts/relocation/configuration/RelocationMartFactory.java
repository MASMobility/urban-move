package com.urbanmove.datamarts.relocation.configuration;

import com.urbanmove.datamarts.relocation.adapters.out.AthenaRelocationOrderReader;
import com.urbanmove.datamarts.relocation.adapters.out.JsonRelocationOrderWriter;
import com.urbanmove.datamarts.relocation.application.RelocationMartBuilder;
import com.urbanmove.datamarts.shared.configuration.OrdersMartFactory;
import com.urbanmove.datamarts.shared.ports.in.MartBuilder;

public record RelocationMartFactory(OrdersMartFactory orders) {

  public static RelocationMartFactory fromEnvironment() {
    return new RelocationMartFactory(OrdersMartFactory.fromEnvironment());
  }

  public MartBuilder builder() {
    return new RelocationMartBuilder(
        new AthenaRelocationOrderReader(orders.lakeReader()),
        new JsonRelocationOrderWriter(orders.rowWriter()),
        orders.jsonConverter(),
        orders.tableReplacer());
  }
}
