package com.urbanmove.shared.ports.out;

import com.urbanmove.shared.domain.model.DomainEvent;
import java.util.List;

public interface EventPublisher {

  void publish(List<DomainEvent> events);
}
