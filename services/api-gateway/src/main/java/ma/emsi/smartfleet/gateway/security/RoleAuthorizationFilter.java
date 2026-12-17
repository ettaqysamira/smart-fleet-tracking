package ma.emsi.smartfleet.gateway.security;

import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.Set;

/**
 * Contrôle grossier des rôles en amont des services (défense en profondeur) :
 * - routes fleet en écriture (POST/PUT/PATCH/DELETE) : ADMIN ou DISPATCHER uniquement ;
 * - routes users en écriture : ADMIN uniquement ;
 * - routes tracking (zones, acquittement d'alertes) en écriture : ADMIN ou DISPATCHER ;
 * sinon 403. Les services appliquent le même contrôle (RBAC côté service).
 */
@Component
public class RoleAuthorizationFilter implements GatewayFilter {

    private static final Set<String> MUTATING = Set.of("POST", "PUT", "PATCH", "DELETE");

    private final ProblemResponses problem;

    public RoleAuthorizationFilter(ProblemResponses problem) {
        this.problem = problem;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String method = exchange.getRequest().getMethod().name();
        String path = exchange.getRequest().getURI().getPath();
        if (!MUTATING.contains(method)) {
            return chain.filter(exchange);
        }
        String role = exchange.getRequest().getHeaders().getFirst("X-User-Role");
        if (isFleetWrite(path)) {
            if (role == null || !(role.equals("ADMIN") || role.equals("DISPATCHER"))) {
                return problem.write(exchange, HttpStatus.FORBIDDEN,
                        "Rôle insuffisant (ADMIN ou DISPATCHER requis)");
            }
        } else if (isUsersWrite(path)) {
            if (role == null || !role.equals("ADMIN")) {
                return problem.write(exchange, HttpStatus.FORBIDDEN, "Rôle insuffisant (ADMIN requis)");
            }
        } else if (isTrackingZoneWrite(path) || isTrackingPointWrite(path) || isAlertAck(path)) {
            if (role == null || !(role.equals("ADMIN") || role.equals("DISPATCHER"))) {
                return problem.write(exchange, HttpStatus.FORBIDDEN,
                        "Rôle insuffisant (ADMIN ou DISPATCHER requis)");
            }
        }
        return chain.filter(exchange);
    }

    private static boolean isFleetWrite(String path) {
        return path.startsWith("/api/v1/fleet");
    }

    private static boolean isUsersWrite(String path) {
        return path.startsWith("/api/v1/users");
    }

    private static boolean isTrackingZoneWrite(String path) {
        return path.startsWith("/api/v1/tracking/zones");
    }

    private static boolean isTrackingPointWrite(String path) {
        return path.startsWith("/api/v1/tracking/points");
    }

    private static boolean isAlertAck(String path) {
        return path.matches("/api/v1/tracking/alerts/.+/acknowledge");
    }
}