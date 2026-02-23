package com.ampcode.connector.auth;

import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AuthService {
  private final OAuthConfig config;
  private final TokenStore store = new TokenStore();
  private final WebClient webClient = WebClient.create();
  private final Map<String, String> verifierByState = new ConcurrentHashMap<>();

  public AuthService(OAuthConfig config) {
    this.config = config;
  }

  public void rememberVerifierForState(String state, String verifier) {
    verifierByState.put(state, verifier);
  }

  public String retrieveAndRemoveVerifier(String state) {
    return verifierByState.remove(state);
  }

  public Mono<String> getAccessToken(String provider) {
    if (!store.needsRefresh(provider)) {
      return store.getAccessToken(provider).switchIfEmpty(Mono.empty());
    }
    return refresh(provider);
  }

  public Mono<String> refresh(String provider) {
    OAuthConfig.ProviderConfig pc = config.getProviders() != null ? config.getProviders().get(provider) : null;
    if (pc == null || pc.getRefreshUrl() == null) return Mono.empty();

    return store.getRefreshToken(provider).flatMap(refreshToken ->
        webClient.post()
            .uri(pc.getRefreshUrl())
            .body(BodyInserters.fromFormData("grant_type", "refresh_token").with("refresh_token", refreshToken).with("client_id", pc.getClientId()))
            .retrieve()
            .bodyToMono(Map.class)
            .flatMap(m -> {
              Object at = m.get("access_token");
              Object rt = m.get("refresh_token");
              Number exp = (Number) m.getOrDefault("expires_in", 3600);
              if (at != null) {
                store.save(provider, at.toString(), rt != null ? rt.toString() : refreshToken, exp.longValue());
                return Mono.just(at.toString());
              }
              return Mono.empty();
            })
    );
  }

  public Mono<Boolean> exchangeCode(String provider, String code, String codeVerifier) {
    OAuthConfig.ProviderConfig pc = config.getProviders() != null ? config.getProviders().get(provider) : null;
    if (pc == null || pc.getTokenUrl() == null) return Mono.just(false);

    return webClient.post()
        .uri(pc.getTokenUrl())
        .body(BodyInserters.fromFormData("grant_type", "authorization_code")
            .with("code", code)
            .with("code_verifier", codeVerifier)
            .with("redirect_uri", pc.getRedirectUri())
            .with("client_id", pc.getClientId()))
        .retrieve()
        .bodyToMono(Map.class)
        .map(m -> {
          Object at = m.get("access_token");
          Object rt = m.get("refresh_token");
          Number exp = (Number) m.getOrDefault("expires_in", 3600);
          if (at != null) {
            store.save(provider, at.toString(), rt != null ? rt.toString() : null, exp.longValue());
            return true;
          }
          return false;
        }).onErrorReturn(false);
  }
}
