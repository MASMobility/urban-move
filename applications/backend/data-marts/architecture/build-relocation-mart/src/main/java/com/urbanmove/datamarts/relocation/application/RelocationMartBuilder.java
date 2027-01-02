package com.urbanmove.datamarts.relocation.application;

import com.urbanmove.datamarts.relocation.ports.out.RelocationOrderReader;
import com.urbanmove.datamarts.relocation.ports.out.RelocationOrderWriter;
import com.urbanmove.datamarts.shared.application.MartTableReplacer;
import com.urbanmove.datamarts.shared.domain.model.MartTable;
import com.urbanmove.datamarts.shared.ports.in.MartBuilder;
import com.urbanmove.datamarts.shared.ports.out.MartTableWriter;
import java.time.LocalDate;
import java.util.List;

public record RelocationMartBuilder(
    RelocationOrderReader reader,
    RelocationOrderWriter writer,
    MartTableWriter converter,
    MartTableReplacer tables)
    implements MartBuilder {

  private static final MartTable ORDERS_AS_JSON =
      new MartTable("relocation", "relocation_orders_json");
  private static final MartTable ORDERS = new MartTable("relocation", "relocation_orders");

  @Override
  public void build(List<LocalDate> changedDays) {
    tables.replace(ORDERS_AS_JSON, (table, run) -> writer.write(table, run, reader.everyOrder()));
    tables.replace(ORDERS, converter);
  }
}
