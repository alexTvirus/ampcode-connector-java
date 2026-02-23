package com.ampcode.connector.services;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.URI;
import java.util.Map;

@Service
public class ProxyService {

  private final WebClient webClient;

  public ProxyService(@Value("${amp.upstream.base-url:https://api.ampcode.com}") String baseUrl) {
    this.webClient = WebClient.builder().baseUrl(baseUrl).build();
  }

  public Mono<ResponseEntity<byte[]>> forwardToUpstream(ServerHttpRequest request, String provider, Map<String, String> headers, Mono<byte[]> body) {
    String forwardPath = request.getURI().getRawPath();
    String query = request.getURI().getRawQuery();
    String uri = forwardPath + (query != null ? "?" + query : "");

    WebClient.RequestBodySpec req = webClient.method(request.getMethod()).uri(uri).headers(h -> {
      headers.forEach(h::add);
    });

    Mono<ClientResponse> resp = req
        .contentType(MediaType.APPLICATION_JSON)
        .body(BodyInserters.fromPublisher(body == null ? Mono.empty() : body, byte[].class))
        .exchangeToMono(Mono::just);

    return resp.flatMap(r -> r.bodyToMono(byte[].class)
        .map(bytes -> ResponseEntity.status(r.statusCode()).headers(r.headers().asHttpHeaders()).body(bytes))
    ).onErrorResume(e -> Mono.just(ResponseEntity.status(502).body(("Upstream error: " + e.getMessage()).getBytes())));
  }

  public Mono<Void> streamToClient(ServerWebExchange exchange, String provider, Map<String, String> headers) {
    ServerHttpResponse clientResp = exchange.getResponse();
    ServerHttpRequest clientReq = exchange.getRequest();
    String uri = clientReq.getURI().getRawPath() + (clientReq.getURI().getRawQuery() != null ? "?" + clientReq.getURI().getRawQuery() : "");

    return webClient.get().uri(uri)
        .accept(MediaType.TEXT_EVENT_STREAM)
        .headers(h -> headers.forEach(h::add))
        .exchangeToMono(clientResponse -> {
          clientResp.setStatusCode(clientResponse.statusCode());
          clientResponse.headers().asHttpHeaders().forEach((k, v) -> clientResp.getHeaders().put(k, v));
          return clientResp.writeWith(clientResponse.bodyToFlux(org.springframework.core.io.buffer.DataBuffer.class));
        })
        .onErrorResume(e -> {
          clientResp.setStatusCode(org.springframework.http.HttpStatus.BAD_GATEWAY);
          byte[] msg = ("Upstream SSE error: " + e.getMessage()).getBytes();
          return clientResp.writeWith(Mono.just(exchange.getResponse().bufferFactory().wrap(msg)));
        });
  }
}
