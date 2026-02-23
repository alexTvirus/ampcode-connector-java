package com.ampcode.connector.controllers;

import com.ampcode.connector.providers.ProviderRegistry;
import com.ampcode.connector.services.ProxyService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.Map;

@RestController
public class ProxyController {

  private final ProviderRegistry providerRegistry;
  private final ProxyService proxyService;

  public ProxyController(ProviderRegistry providerRegistry, ProxyService proxyService) {
    this.providerRegistry = providerRegistry;
    this.proxyService = proxyService;
  }

  @RequestMapping(path = "/api/provider/{provider}/v1/**", method = {RequestMethod.GET, RequestMethod.POST, RequestMethod.PUT, RequestMethod.DELETE})
  public Mono<?> proxy(
      ServerWebExchange exchange,
      @PathVariable("provider") String provider,
      @RequestHeader Map<String, String> headers,
      @RequestBody(required = false) Mono<byte[]> body
  ) {
    String accept = headers.getOrDefault("accept", "");
    boolean wantsSse = accept.contains(MediaType.TEXT_EVENT_STREAM_VALUE);

    if (wantsSse) {
      return proxyService.streamToClient(exchange, provider, headers);
    }

    if (providerRegistry.hasProvider(provider)) {
      return providerRegistry.handle(provider, exchange.getRequest(), headers, body);
    }
    return proxyService.forwardToUpstream(exchange.getRequest(), provider, headers, body);
  }
}
