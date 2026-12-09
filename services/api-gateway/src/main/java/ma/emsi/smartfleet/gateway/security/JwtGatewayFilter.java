package ma.emsi.smartfleet.gateway.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Valide le JWT client (signature + expiration + type access) sur les routes protégées,
 * puis propage l'identité en en-têtes internes de confiance :
 * X-User-Id, X-Company-Id, X-User-Role. Le header Authorization n'est pas transmis.
 * Jeton absent / invalide / expiré → 401.
 */
@Component
public class JwtGatewayFilter implements GatewayFilter {

    private final JwtService jwtService;
    private final ProblemResponses problem;

    public JwtGatewayFilter(JwtService jwtService, ProblemResponses problem) {
        this.jwtService = jwtService;
        this.problem = problem;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String authorization = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return problem.write(exchange, HttpStatus.UNAUTHORIZED, "Non authentifié");
        }
        Claims claims;
        try {
            claims = jwtService.parse(authorization.substring(7));
        } catch (JwtException | IllegalArgumentException e) {
            return problem.write(exchange, HttpStatus.UNAUTHORIZED, "Jeton invalide ou expiré");
        }
        if (!jwtService.isAccessToken(claims)) {
            return problem.write(exchange, HttpStatus.UNAUTHORIZED, "Jeton invalide");
        }
        ServerHttpRequest propagated = exchange.getRequest().mutate()
                .headers(h -> {
                    h.set("X-User-Id", String.valueOf(jwtService.getUserId(claims)));
                    h.set("X-Company-Id", String.valueOf(jwtService.getCompanyId(claims)));
                    h.set("X-User-Role", jwtService.getRole(claims));
                    h.remove(HttpHeaders.AUTHORIZATION);
                })
                .build();
        return chain.filter(exchange.mutate().request(propagated).build());
    }
}