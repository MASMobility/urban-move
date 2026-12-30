package com.urbanmove.datamarts.bookings.adapters.out;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.urbanmove.datamarts.bookings.application.BookingMartBuilder;
import com.urbanmove.datamarts.shared.FakeAthenaClient;
import com.urbanmove.datamarts.shared.InMemoryDynamoDbClient;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

class BookingAdaptersTest {

  @Test
  void aReservationOfTheLakeBecomesOneItemAndCountsInItsZone() {
    FakeAthenaClient athena =
        new FakeAthenaClient(
                "reservation_id", "user_id", "vehicle_id", "zone_id", "reserved_at", "expires_at",
                "confirmed_at", "ride_started_at", "cancelled_at", "expired_at", "cancel_reason")
            .row(
                "res-1", "user-1", "vehicle-1", "zone-a", "2026-12-13 10:00:00.000",
                "2026-12-13T10:15:00Z", null, null, "2026-12-13 10:05:00.000", null,
                "user_request");
    InMemoryDynamoDbClient dynamoDb = new InMemoryDynamoDbClient();

    new BookingMartBuilder(
            new AthenaReservationReader(athena.lakeReader()),
            new DynamoDbBookingStore(dynamoDb.writerOf("bookings"), dynamoDb.writerOf("totals")))
        .build(List.of(LocalDate.of(2026, 12, 13)));

    Map<String, AttributeValue> reservation = dynamoDb.itemsOf("bookings").getFirst();
    assertEquals("cancelled", reservation.get("status").s());
    assertEquals("2026-12-13T10:05:00Z", reservation.get("endedAt").s());
    assertFalse(reservation.containsKey("confirmedAt"));

    Map<String, AttributeValue> totals = dynamoDb.itemsOf("totals").getFirst();
    assertEquals("2026-12-13", totals.get("day").s());
    assertEquals("1", totals.get("cancelled").n());
    assertEquals("0", totals.get("converted").n());
  }
}
