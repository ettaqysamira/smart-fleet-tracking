package ma.emsi.smartfleet.gateway.security;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * Supprime systématiquement les en-têtes d'identité internes s'ils viennent du client
 * (X-Company-Id, X-User-Id, X-User-Role, X-Internal-Token). Ils ne peuvent être
 * réintroduits que par la Gateway (à partir du JWT) ou par un appel interne de confiance.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class StripClientHeadersFilter implements GlobalFilter {

    private static final List<String> SPOOFABLE_HEADERS =
            List.of("X-Company-Id", "X-User-Id", "X-User-Role", "X-Internal-Token");

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest sanitized = exchange.getRequest().mutate()
                .headers(headers -> SPOOFABLE_HEADERS.forEach(headers::remove))
                .build();
        return chain.filter(exchange.mutate().request(sanitized).build());
    }
}