package com.urbanmove.datamarts.bookings.configuration;

import com.urbanmove.datamarts.bookings.adapters.out.AthenaReservationReader;
import com.urbanmove.datamarts.bookings.adapters.out.DynamoDbBookingStore;
import com.urbanmove.datamarts.bookings.application.BookingMartBuilder;
import com.urbanmove.datamarts.bookings.ports.out.BookingStore;
import com.urbanmove.datamarts.shared.configuration.AthenaFactory;
import com.urbanmove.datamarts.shared.configuration.ItemWriterFactory;
import com.urbanmove.datamarts.shared.ports.in.MartBuilder;
import com.urbanmove.shared.configuration.LambdaConfiguration;

public record BookingMartFactory(AthenaFactory athena, ItemWriterFactory writers) {

  public static BookingMartFactory fromEnvironment() {
    LambdaConfiguration configuration = LambdaConfiguration.fromEnvironment();
    return new BookingMartFactory(
        AthenaFactory.of(configuration), ItemWriterFactory.of(configuration));
  }

  public MartBuilder builder() {
    return new BookingMartBuilder(new AthenaReservationReader(athena.lakeReader()), store());
  }

  private BookingStore store() {
    return new DynamoDbBookingStore(
        writers.writerOf("TABLE_BOOKINGS_MART"), writers.writerOf("TABLE_BOOKINGS_TOTALS_MART"));
  }
}
