package com.ampcode.connector.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

public final class PkceUtil {
  private static final SecureRandom RANDOM = new SecureRandom();

  public static String generateCodeVerifier() {
    byte[] b = new byte[64];
    RANDOM.nextBytes(b);
    return base64UrlEncode(b);
  }

  public static String generateCodeChallenge(String verifier) {
    try {
      MessageDigest md = MessageDigest.getInstance("SHA-256");
      byte[] digest = md.digest(verifier.getBytes(StandardCharsets.US_ASCII));
      return base64UrlEncode(digest);
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  private static String base64UrlEncode(byte[] b) {
    return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
  }
}
