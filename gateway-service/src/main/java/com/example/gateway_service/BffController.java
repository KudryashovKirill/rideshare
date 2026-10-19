package com.example.gateway_service;

import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.server.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.Map;

@RestController
public class BffController {

    @GetMapping("/bff/csrf")
    public Mono<Map<String, String>> csrf(ServerWebExchange exchange) {
        Mono<CsrfToken> token = exchange.getAttribute(CsrfToken.class.getName());
        return token != null
                ? token.map(value -> Map.of(
                "headerName", value.getHeaderName(),
                "parameterName", value.getParameterName(),
                "token", value.getToken()))
                : Mono.empty();
    }

    @GetMapping("/bff/me")
    public Mono<Map<String, String>> me(Authentication authentication) {
        if (authentication == null) {
            return Mono.empty();
        }
        String name = authentication.getPrincipal() instanceof OidcUser user
                ? user.getPreferredUsername()
                : authentication.getName();

        return Mono.just(Map.of("name", name));
    }
}
