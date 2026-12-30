package com.urbanmove.datamarts.zones.adapters.out;

import com.urbanmove.datamarts.shared.adapters.out.DynamoDbItem;
import com.urbanmove.datamarts.zones.domain.model.WeeklySchedule;
import com.urbanmove.datamarts.zones.domain.model.ZoneChange;
import com.urbanmove.datamarts.zones.domain.model.ZoneDetails;
import com.urbanmove.datamarts.zones.domain.model.ZoneRestriction;
import com.urbanmove.datamarts.zones.ports.out.ZoneStore;
import java.util.List;

import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.ConditionalCheckFailedException;

public record DynamoDbZoneStore(DynamoDbClient dynamoDb, String table) implements ZoneStore {

  @Override
  public void applyUnlessOlder(ZoneChange change) {
    try {
      update(change.zoneId(), updateFor(change));
    } catch (ConditionalCheckFailedException olderThanTheStoredVersion) { }
  }

  private void update(String zoneId, ZoneUpdate update) {
    dynamoDb.updateItem(
        request ->
            request
                .tableName(table)
                .key(new DynamoDbItem().text("zoneId", zoneId).attributes())
                .conditionExpression("attribute_not_exists(#version) OR #version <= :version")
                .updateExpression(update.expression())
                .expressionAttributeNames(update.names())
                .expressionAttributeValues(update.values()));
  }

  private static ZoneUpdate updateFor(ZoneChange change) {
    return change.type().keepsTheZone()
        ? new ZoneUpdate(withDetails(commonTo(change), change.details()), "deletedAt")
        : new ZoneUpdate(commonTo(change).text("deletedAt", change.changedAt()), "kind");
  }

  private static DynamoDbItem commonTo(ZoneChange change) {
    return new DynamoDbItem()
        .number("version", change.version())
        .text("updatedAt", change.changedAt());
  }

  private static DynamoDbItem withDetails(DynamoDbItem item, ZoneDetails details) {
    return item.optionalText("kind", details.kind())
        .optionalText("name", details.name())
        .optionalText("parentZoneId", details.parentZoneId())
        .optionalNumber("capacity", details.capacity())
        .optionalText("geometry", details.geometry())
        .optionalGroups("restrictions", details.restrictions().map(DynamoDbZoneStore::toItems));
  }

  private static List<DynamoDbItem> toItems(List<ZoneRestriction> restrictions) {
    return restrictions.stream().map(DynamoDbZoneStore::toItem).toList();
  }

  private static DynamoDbItem toItem(ZoneRestriction restriction) {
    return new DynamoDbItem()
        .text("restrictionId", restriction.restrictionId())
        .text("type", restriction.type().label())
        .optionalText("name", restriction.name())
        .text("geometry", restriction.geometry())
        .optionalGroup("schedule", restriction.schedule().map(DynamoDbZoneStore::toItem));
  }

  private static DynamoDbItem toItem(WeeklySchedule schedule) {
    return new DynamoDbItem()
        .texts("days", schedule.days())
        .text("from", schedule.from())
        .text("to", schedule.to());
  }
}
