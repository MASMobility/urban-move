package com.urbanmove.shared.domain.model;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.UUID;

public final class DeterministicId {

  private static final UUID NAMESPACE = UUID.fromString("6ba7b811-9dad-11d1-80b4-00c04fd430c8");
  private static final long VERSION_5 = 0x5000L;
  private static final long RFC_VARIANT = 0x8000000000000000L;

  private DeterministicId() {}

  public static String of(String naturalKey) {
    ByteBuffer hash = ByteBuffer.wrap(sha1(bytesOf(naturalKey)));
    long first = hash.getLong() & ~0xF000L | VERSION_5;
    long second = hash.getLong() & 0x3FFFFFFFFFFFFFFFL | RFC_VARIANT;
    return new UUID(first, second).toString();
  }

  private static byte[] bytesOf(String naturalKey) {
    byte[] name = naturalKey.getBytes(StandardCharsets.UTF_8);
    return ByteBuffer.allocate(2 * Long.BYTES + name.length)
        .putLong(NAMESPACE.getMostSignificantBits())
        .putLong(NAMESPACE.getLeastSignificantBits())
        .put(name)
        .array();
  }

  private static byte[] sha1(byte[] content) {
    try {
      return MessageDigest.getInstance("SHA-1").digest(content);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }
}
