package com.ampcode.connector.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import reactor.core.publisher.Mono;

import java.io.File;
import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class TokenStore {
  static class Token {
    public String accessToken;
    public String refreshToken;
    public Instant expiresAt;
  }

  private final Map<String, Token> store = new ConcurrentHashMap<>();
  private final File file;
  private final ObjectMapper mapper = new ObjectMapper();

  public TokenStore() {
    this.file = new File("tokens.json");
    loadFromDisk();
  }

  private void loadFromDisk() {
    if (!file.exists()) return;
    try {
      Map<String, Token> m = mapper.readValue(file, mapper.getTypeFactory().constructMapType(Map.class, String.class, Token.class));
      store.putAll(m);
    } catch (IOException e) {
      // ignore load errors
    }
  }

  private void persist() {
    try {
      mapper.writerWithDefaultPrettyPrinter().writeValue(file, store);
    } catch (IOException e) {
      // ignore persist errors
    }
  }

  public void save(String provider, String accessToken, String refreshToken, long expiresInSeconds) {
    Token t = new Token();
    t.accessToken = accessToken;
    t.refreshToken = refreshToken;
    t.expiresAt = Instant.now().plusSeconds(expiresInSeconds);
    store.put(provider, t);
    persist();
  }

  public Mono<String> getAccessToken(String provider) {
    Token t = store.get(provider);
    if (t == null) return Mono.empty();
    return Mono.just(t.accessToken);
  }

  public boolean needsRefresh(String provider) {
    Token t = store.get(provider);
    if (t == null) return false;
    return Instant.now().isAfter(t.expiresAt.minusSeconds(60));
  }

  public Mono<String> getRefreshToken(String provider) {
    Token t = store.get(provider);
    if (t == null) return Mono.empty();
    return Mono.justOrEmpty(t.refreshToken);
  }
}
