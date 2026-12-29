package com.urbanmove.shared.adapters.in;

public record QueuedMessage(String id, String body) {

  @Override
  public String toString() {
    return "Message " + id;
  }
}
