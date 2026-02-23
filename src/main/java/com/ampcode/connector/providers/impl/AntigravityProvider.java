package com.ampcode.connector.providers.impl;

import com.ampcode.connector.auth.AuthService;
import com.ampcode.connector.providers.Provider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.Map;

@Component
public class AntigravityProvider implements Provider {
  private final WebClient client;
  private final AuthService authService;

  public AntigravityProvider(@Value("${providers.antigravity.base-url:https://api.antigravity.com}") String baseUrl, AuthService authService) {
    this.client = WebClient.builder().baseUrl(baseUrl).build();
    this.authService = authService;
  }

  @Override
  public Mono<ResponseEntity<byte[]>> handle(ServerHttpRequest request, Map<String, String> headers, Mono<byte[]> body) {
    String uri = request.getURI().getRawPath() + (request.getURI().getRawQuery() != null ? "?" + request.getURI().getRawQuery() : "");
    return authService.getAccessToken("antigravity").defaultIfEmpty("")
        .flatMap(token -> client.method(request.getMethod()).uri(uri)
            .headers(h -> headers.forEach(h::add))
            .header(HttpHeaders.AUTHORIZATION, token.isEmpty() ? "" : "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .body(BodyInserters.fromPublisher(body == null ? Mono.empty() : body, byte[].class))
            .exchangeToMono(resp -> resp.bodyToMono(byte[].class).map(b -> ResponseEntity.status(resp.statusCode()).headers(resp.headers().asHttpHeaders()).body(b)))
        );
  }
}
