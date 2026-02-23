package com.ampcode.connector.providers;

import org.springframework.http.ResponseEntity;
import org.springframework.http.server.reactive.ServerHttpRequest;
import reactor.core.publisher.Mono;

import java.util.Map;

public interface Provider {
  Mono<ResponseEntity<byte[]>> handle(ServerHttpRequest request, Map<String, String> headers, Mono<byte[]> body);
}
