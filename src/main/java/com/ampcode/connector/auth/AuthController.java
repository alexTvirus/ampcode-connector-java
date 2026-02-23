package com.ampcode.connector.auth;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.URI;
import java.util.Map;
import java.util.UUID;

@Controller
public class AuthController {

  private final OAuthConfig config;
  private final AuthService authService;

  public AuthController(OAuthConfig config, AuthService authService) {
    this.config = config;
    this.authService = authService;
  }

  @GetMapping("/auth/{provider}/start")
  public Mono<ResponseEntity<Void>> start(@PathVariable("provider") String provider) {
    OAuthConfig.ProviderConfig pc = config.getProviders() != null ? config.getProviders().get(provider) : null;
    if (pc == null || pc.getAuthorizeUrl() == null) return Mono.just(ResponseEntity.notFound().build());

    String state = UUID.randomUUID().toString();
    String verifier = PkceUtil.generateCodeVerifier();
    String challenge = PkceUtil.generateCodeChallenge(verifier);
    authService.rememberVerifierForState(state, verifier);

    String uri = pc.getAuthorizeUrl() + "?response_type=code&client_id=" + pc.getClientId()
        + "&redirect_uri=" + pc.getRedirectUri()
        + "&scope=" + (pc.getScope() != null ? pc.getScope() : "")
        + "&state=" + state
        + "&code_challenge=" + challenge
        + "&code_challenge_method=S256";

    return Mono.just(ResponseEntity.status(HttpStatus.FOUND).location(URI.create(uri)).build());
  }

  @GetMapping("/auth/{provider}/callback")
  public Mono<ResponseEntity<String>> callback(@PathVariable("provider") String provider, @RequestParam MultiValueMap<String, String> params) {
    String code = params.getFirst("code");
    String state = params.getFirst("state");
    if (code == null || state == null) return Mono.just(ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Missing code or state"));
    String verifier = authService.retrieveAndRemoveVerifier(state);
    if (verifier == null) return Mono.just(ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Unknown state"));

    return authService.exchangeCode(provider, code, verifier)
        .map(ok -> ok ? ResponseEntity.ok("Authorized") : ResponseEntity.status(HttpStatus.BAD_GATEWAY).body("Token exchange failed"));
  }
}
