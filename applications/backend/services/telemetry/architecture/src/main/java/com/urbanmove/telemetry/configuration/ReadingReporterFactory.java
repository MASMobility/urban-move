package com.urbanmove.telemetry.configuration;

import com.urbanmove.shared.adapters.out.EventBridgeEventPublisher;
import com.urbanmove.shared.adapters.out.EventProducer;
import com.urbanmove.shared.adapters.out.LambdaActivityLog;
import com.urbanmove.shared.configuration.AwsClientFactory;
import com.urbanmove.shared.configuration.LambdaConfiguration;
import com.urbanmove.shared.ports.out.ActivityLog;
import com.urbanmove.shared.ports.out.EventPublisher;
import com.urbanmove.telemetry.application.WarningReadingReporter;
import com.urbanmove.telemetry.domain.rules.LowBatteryRule;
import com.urbanmove.telemetry.ports.in.ReadingReporter;
import software.amazon.awssdk.services.eventbridge.EventBridgeClient;

public record ReadingReporterFactory(LambdaConfiguration configuration, ActivityLog log) {

  private static final EventProducer TELEMETRY =
      new EventProducer("Telemetry", "urbanmove.telemetry");

  public static ReadingReporterFactory fromEnvironment() {
    return new ReadingReporterFactory(
        LambdaConfiguration.fromEnvironment(), new LambdaActivityLog());
  }

  public ReadingReporter reporter() {
    return new WarningReadingReporter(lowBattery(), publisher());
  }

  private LowBatteryRule lowBattery() {
    return new LowBatteryRule((int) configuration.requiredNumber("LOW_BATTERY_PCT"));
  }

  private EventPublisher publisher() {
    EventBridgeClient client = AwsClientFactory.create(EventBridgeClient.builder());
    return new EventBridgeEventPublisher(
        client, configuration.required("EVENT_BUS_NAME"), TELEMETRY);
  }
}
