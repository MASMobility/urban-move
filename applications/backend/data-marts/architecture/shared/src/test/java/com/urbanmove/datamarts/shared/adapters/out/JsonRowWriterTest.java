package com.urbanmove.datamarts.shared.adapters.out;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.urbanmove.datamarts.shared.domain.model.MartTable;
import com.urbanmove.shared.InMemoryObjectStore;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class JsonRowWriterTest {

  private static final Instant RUN = Instant.parse("2026-12-13T10:00:00Z");

  @Test
  void eachRowIsALineInTheFolderOfItsRunAndAMissingValueIsLeftOut() {
    InMemoryObjectStore files = new InMemoryObjectStore();
    JsonRow full =
        new JsonRow()
            .text("id", "a")
            .optionalTimestamp("closed_at", Optional.of(RUN))
            .optionalNumber("minutes", Optional.of(5L));
    JsonRow empty =
        new JsonRow()
            .text("id", "b")
            .optionalTimestamp("closed_at", Optional.empty())
            .optionalNumber("minutes", Optional.empty());

    new JsonRowWriter(files)
        .write(new MartTable("maintenance", "orders"), RUN, List.of(full, empty));

    assertEquals(
        Map.of(
            "maintenance/orders/run=20261213T100000.000Z/rows.json",
            """
            {"id":"a","closed_at":"2026-12-13 10:00:00.000","minutes":5}
            {"id":"b"}"""),
        files.files);
  }
}
