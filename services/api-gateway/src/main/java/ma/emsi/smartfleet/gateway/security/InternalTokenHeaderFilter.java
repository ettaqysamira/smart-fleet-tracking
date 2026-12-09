package ma.emsi.smartfleet.gateway.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import reactor.core.publisher.Mono;

/**
 * Ajoute le jeton interne partagé (X-Internal-Token) à toute requête /api/v1/**
 * transmise aux services, pour qu'ils puissent vérifier que la requête vient bien
 * de la Gateway et non d'un appel direct.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class InternalTokenHeaderFilter implements GlobalFilter {

    private final String internalToken;

    public InternalTokenHeaderFilter(
            @Value("${smartfleet.security.internal-token}") String internalToken) {
        this.internalToken = internalToken;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        if (exchange.getRequest().getURI().getPath().startsWith("/api/v1")) {
            ServerHttpRequest request = exchange.getRequest().mutate()
                    .headers(h -> h.set("X-Internal-Token", internalToken))
                    .build();
            return chain.filter(exchange.mutate().request(request).build());
        }
        return chain.filter(exchange);
    }
}
