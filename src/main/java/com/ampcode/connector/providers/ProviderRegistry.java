package com.ampcode.connector.providers;

import com.ampcode.connector.providers.impl.AnthropicProvider;
import com.ampcode.connector.providers.impl.AntigravityProvider;
import com.ampcode.connector.providers.impl.CodexProvider;
import com.ampcode.connector.providers.impl.GeminiProvider;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.HashMap;
import java.util.Map;

@Component
public class ProviderRegistry {
  private final Map<String, Provider> providers = new HashMap<>();

  public ProviderRegistry(AnthropicProvider anthropic, CodexProvider codex, GeminiProvider gemini, AntigravityProvider antigravity) {
    providers.put("anthropic", anthropic);
    providers.put("codex", codex);
    providers.put("gemini", gemini);
    providers.put("antigravity", antigravity);
  }

  public boolean hasProvider(String name) {
    return providers.containsKey(name);
  }

  public Mono<ResponseEntity<byte[]>> handle(String name, org.springframework.http.server.reactive.ServerHttpRequest request, Map<String, String> headers, Mono<byte[]> body) {
    Provider p = providers.get(name);
    if (p == null) {
      return Mono.just(ResponseEntity.notFound().build());
    }
    return p.handle(request, headers, body);
  }
}
