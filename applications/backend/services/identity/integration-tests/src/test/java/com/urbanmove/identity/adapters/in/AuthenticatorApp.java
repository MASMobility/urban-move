package com.urbanmove.identity.adapters.in;

import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.time.Duration;
import java.time.Instant;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

final class AuthenticatorApp {

  private static final String BASE32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
  private static final int SECONDS_PER_CODE = 30;

  private final byte[] key;
  private long lastStep;

  AuthenticatorApp(String secretCode) {
    this.key = decode(secretCode);
  }

  String nextCode() {
    waitUntilTheCodeChanges();
    lastStep = Instant.now().getEpochSecond() / SECONDS_PER_CODE;
    return codeAt(lastStep);
  }

  private void waitUntilTheCodeChanges() {
    Instant nextCode = Instant.ofEpochSecond((lastStep + 1) * SECONDS_PER_CODE);
    try {
      Thread.sleep(Math.max(0, Duration.between(Instant.now(), nextCode).toMillis() + 1));
    } catch (InterruptedException e) {
      throw new IllegalStateException(e);
    }
  }

  private String codeAt(long step) {
    byte[] hash = sign(ByteBuffer.allocate(Long.BYTES).putLong(step).array());
    int offset = hash[hash.length - 1] & 0xf;
    int number = ByteBuffer.wrap(hash).getInt(offset) & Integer.MAX_VALUE;
    return "%06d".formatted(number % 1_000_000);
  }

  private byte[] sign(byte[] step) {
    try {
      Mac mac = Mac.getInstance("HmacSHA1");
      mac.init(new SecretKeySpec(key, "HmacSHA1"));
      return mac.doFinal(step);
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException(e);
    }
  }

  private static byte[] decode(String text) {
    ByteBuffer bytes = ByteBuffer.allocate(text.length() * 5 / 8);
    int buffer = 0;
    int bits = 0;
    for (char letter : text.toCharArray()) {
      buffer = buffer << 5 | BASE32.indexOf(letter);
      bits += 5;
      if (bits >= 8 && bytes.hasRemaining()) {
        bits -= 8;
        bytes.put((byte) (buffer >> bits));
      }
    }
    return bytes.array();
  }
}
