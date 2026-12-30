package com.urbanmove.datamarts.shared.adapters.out;

import static java.util.stream.Collectors.joining;

import com.urbanmove.shared.adapters.ResourceReader;
import java.time.LocalDate;
import java.util.List;

public record LakeQuery(String template) {

  public static LakeQuery fromResource(String name) {
    return new LakeQuery(ResourceReader.read(name));
  }

  public LakeQuery onDays(List<LocalDate> days) {
    return with("days", days.stream().map("'%s'"::formatted).collect(joining(", ")));
  }

  public LakeQuery with(String name, String value) {
    return new LakeQuery(template.replace("{{%s}}".formatted(name), value));
  }
}
