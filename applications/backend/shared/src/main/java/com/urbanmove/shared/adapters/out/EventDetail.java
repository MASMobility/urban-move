package com.urbanmove.shared.adapters.out;

import com.urbanmove.shared.domain.model.DomainEvent;
import java.util.Map;

record EventDetail(EventMetadata metadata, Map<String, Object> data) {

  static EventDetail of(DomainEvent event, EventProducer producer) {
    return new EventDetail(EventMetadata.of(event, producer), event.data());
  }
}
