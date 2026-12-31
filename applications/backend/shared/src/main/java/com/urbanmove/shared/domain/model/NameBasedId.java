package com.urbanmove.shared.domain.model;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.UUID;

public final class NameBasedId {

  private static final UUID NAMESPACE = UUID.fromString("6ba7b811-9dad-11d1-80b4-00c04fd430c8");
  private static final long VERSION_5 = 0x5000L;
  private static final long VARIANT = 0x8000000000000000L;

  private NameBasedId() {}

  public static String of(String name) {
    ByteBuffer hash = ByteBuffer.wrap(sha1(NAMESPACE, name));
    long high = hash.getLong() & ~0xF000L | VERSION_5;
    long low = hash.getLong() & 0x3FFFFFFFFFFFFFFFL | VARIANT;
    return new UUID(high, low).toString();
  }

  private static byte[] sha1(UUID namespace, String name) {
    try {
      return MessageDigest.getInstance("SHA-1").digest(bytesOf(namespace, name));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }

  private static byte[] bytesOf(UUID namespace, String name) {
    byte[] text = name.getBytes(StandardCharsets.UTF_8);
    ByteBuffer bytes = ByteBuffer.allocate(Long.BYTES * 2 + text.length);
    bytes.putLong(namespace.getMostSignificantBits()).putLong(namespace.getLeastSignificantBits());
    return bytes.put(text).array();
  }
}
