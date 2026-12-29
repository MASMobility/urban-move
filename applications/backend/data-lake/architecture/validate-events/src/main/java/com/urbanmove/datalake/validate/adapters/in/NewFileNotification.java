package com.urbanmove.datalake.validate.adapters.in;

import com.fasterxml.jackson.databind.JsonNode;
import com.urbanmove.shared.adapters.JsonDeserializer;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

record NewFileNotification(List<String> keys) {

  static NewFileNotification parse(String body) {
    return new NewFileNotification(
        JsonDeserializer.read(body).path("Records").valueStream()
            .map(NewFileNotification::keyOf)
            .toList());
  }

  private static String keyOf(JsonNode created) {
    String encodedKey = created.path("s3").path("object").path("key").asText();
    return URLDecoder.decode(encodedKey, StandardCharsets.UTF_8);
  }
}
