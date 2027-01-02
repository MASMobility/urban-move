package com.urbanmove.datamarts.maintenance.application;

import com.urbanmove.datamarts.maintenance.ports.out.MaintenanceOrderReader;
import com.urbanmove.datamarts.maintenance.ports.out.MaintenanceOrderWriter;
import com.urbanmove.datamarts.shared.application.MartTableReplacer;
import com.urbanmove.datamarts.shared.domain.model.MartTable;
import com.urbanmove.datamarts.shared.ports.in.MartBuilder;
import com.urbanmove.datamarts.shared.ports.out.MartTableWriter;
import java.time.LocalDate;
import java.util.List;

public record MaintenanceMartBuilder(
    MaintenanceOrderReader reader,
    MaintenanceOrderWriter writer,
    MartTableWriter converter,
    MartTableWriter incidents,
    MartTableReplacer tables)
    implements MartBuilder {

  private static final MartTable ORDERS_AS_JSON =
      new MartTable("maintenance", "maintenance_orders_json");
  private static final MartTable ORDERS = new MartTable("maintenance", "maintenance_orders");
  private static final MartTable INCIDENTS = new MartTable("maintenance", "incidents");

  @Override
  public void build(List<LocalDate> changedDays) {
    tables.replace(ORDERS_AS_JSON, (table, run) -> writer.write(table, run, reader.everyOrder()));
    tables.replace(ORDERS, converter);
    tables.replace(INCIDENTS, incidents);
  }
}
