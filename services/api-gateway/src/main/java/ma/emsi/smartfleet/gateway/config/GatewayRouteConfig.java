package ma.emsi.smartfleet.gateway.config;

import ma.emsi.smartfleet.gateway.security.JwtGatewayFilter;
import ma.emsi.smartfleet.gateway.security.RoleAuthorizationFilter;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Routes explicites de la Gateway (Étape 3b).
 * - Routes publiques limitées à login / refresh / forgot-password / reset-password.
 * - Toute autre route /api/v1/** exige un JWT valide (filtre JwtGatewayFilter → 401 sinon).
 * - Les en-têtes d'identité (X-Company-Id, X-User-Id, X-User-Role) sont systématiquement
 *   supprimés s'ils viennent du client (StripClientHeadersFilter, ordre le plus élevé),
 *   puis réinjectés par la Gateway à partir du JWT.
 */
@Configuration
public class GatewayRouteConfig {

    @Bean
    public RouteLocator apiRoutes(RouteLocatorBuilder builder,
                                  JwtGatewayFilter jwtGatewayFilter,
                                  RoleAuthorizationFilter roleAuthorizationFilter) {
        return builder.routes()
                // 1. Routes publiques d'authentification (aucun JWT requis).
                .route("auth-public", r -> r
                        .path("/api/v1/auth/login",
                                "/api/v1/auth/refresh",
                                "/api/v1/auth/forgot-password",
                                "/api/v1/auth/reset-password")
                        .uri("lb://auth-service"))
                // 2. Reste d'auth-service (logout, /me) : JWT requis.
                .route("auth-protected", r -> r
                        .path("/api/v1/auth/**")
                        .filters(f -> f.filter(jwtGatewayFilter))
                        .uri("lb://auth-service"))
                // 3. Gestion des comptes : JWT + rôle (écriture ADMIN).
                .route("users", r -> r
                        .path("/api/v1/users/**")
                        .filters(f -> f.filter(jwtGatewayFilter).filter(roleAuthorizationFilter))
                        .uri("lb://auth-service"))
                // 4. Fleet : JWT + contrôle de rôle en écriture.
                .route("fleet", r -> r
                        .path("/api/v1/fleet/**")
                        .filters(f -> f.filter(jwtGatewayFilter).filter(roleAuthorizationFilter))
                        .uri("lb://fleet-service"))
                // 4b. Missions (Étape 7) : JWT ; RBAC côté service (ADMIN/DISPATCHER
                //     pour les écritures, chauffeur assigné pour démarrer/terminer).
                .route("mission", r -> r
                        .path("/api/v1/missions/**", "/api/v1/shipments/**")
                        .filters(f -> f.filter(jwtGatewayFilter))
                        .uri("lb://mission-service"))
                // 5. Tracking : JWT ; écritures des zones et acquittement d'alertes réservés
                //    ADMIN/DISPATCHER ; ingestion des positions ouverte aux rôles authentifiés.
                .route("tracking", r -> r
                        .path("/api/v1/tracking/**")
                        .filters(f -> f.filter(jwtGatewayFilter).filter(roleAuthorizationFilter))
                        .uri("lb://tracking-service"))
                // 6. Tracking WebSocket/STOMP : JWT requis à la connexion.
                .route("tracking-ws", r -> r
                        .path("/ws/**")
                        .filters(f -> f.filter(jwtGatewayFilter))
                        .uri("lb://tracking-service"))
                // 7. routing-ai-service (FastAPI, non enregistré dans Eureka) : JWT requis.
                .route("routing-ai", r -> r
                        .path("/api/v1/routes/**", "/api/v1/vrp/**", "/api/v1/detection/**")
                        .filters(f -> f.filter(jwtGatewayFilter))
                        .uri("http://routing-ai-service:8004"))
                .build();
    }
}