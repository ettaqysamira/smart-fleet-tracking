package ma.emsi.smartfleet.gateway.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Tests unitaires des filtres de sécurité de la Gateway (sans serveur).
 * Couvrent : nettoyage des en-têtes client, 401 sur jeton absent/expiré/falsifié,
 * propagation X-User-Id/X-Company-Id/X-User-Role, 403 sur écriture DRIVER.
 */
class GatewaySecurityTest {

    private static final String SECRET = "dev_jwt_secret_min_256_bits_a_changer";
    private static final SecretKey KEY = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));

    private final JwtService jwtService = new JwtService(SECRET);
    private final ProblemResponses problem = new ProblemResponses(new ObjectMapper());
    private final JwtGatewayFilter jwtFilter = new JwtGatewayFilter(jwtService, problem);
    private final RoleAuthorizationFilter roleFilter = new RoleAuthorizationFilter(problem);
    private final StripClientHeadersFilter stripFilter = new StripClientHeadersFilter();

    private String accessToken(long ttlMs, String role, long companyId, long userId) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("companyId", companyId)
                .claim("role", role)
                .claim("type", "access")
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusMillis(ttlMs)))
                .signWith(KEY)
                .compact();
    }

    private MockServerWebExchange exchange(MockServerHttpRequest request) {
        return MockServerWebExchange.from(request);
    }

    @Test
    void jetonValidePropageIdentite() {
        MockServerHttpRequest request = MockServerHttpRequest
                .method(HttpMethod.GET, "http://localhost/api/v1/fleet/vehicles")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken(900_000, "ADMIN", 1, 42))
                .build();
        MockServerWebExchange ex = exchange(request);
        GatewayFilterChain chain = mock(GatewayFilterChain.class);
        when(chain.filter(any())).thenReturn(Mono.empty());

        jwtFilter.filter(ex, chain).block();

        org.mockito.ArgumentCaptor<ServerWebExchange> captor =
                org.mockito.ArgumentCaptor.forClass(ServerWebExchange.class);
        verify(chain).filter(captor.capture());
        HttpHeaders propagated = captor.getValue().getRequest().getHeaders();
        assertThat(propagated.getFirst("X-User-Id")).isEqualTo("42");
        assertThat(propagated.getFirst("X-Company-Id")).isEqualTo("1");
        assertThat(propagated.getFirst("X-User-Role")).isEqualTo("ADMIN");
        assertThat(propagated.getFirst(HttpHeaders.AUTHORIZATION)).isNull();
    }

    @Test
    void jetonAbsentRefuse401() {
        MockServerWebExchange ex = exchange(MockServerHttpRequest
                .method(HttpMethod.GET, "http://localhost/api/v1/fleet/vehicles").build());
        GatewayFilterChain chain = mock(GatewayFilterChain.class);

        jwtFilter.filter(ex, chain).block();

        verify(chain, never()).filter(any());
        assertThat(ex.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void jetonExpireRefuse401() {
        MockServerWebExchange ex = exchange(MockServerHttpRequest
                .method(HttpMethod.GET, "http://localhost/api/v1/fleet/vehicles")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken(-1_000, "ADMIN", 1, 42))
                .build());
        GatewayFilterChain chain = mock(GatewayFilterChain.class);

        jwtFilter.filter(ex, chain).block();

        verify(chain, never()).filter(any());
        assertThat(ex.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void jetonFalsifieRefuse401() {
        String tampered = accessToken(900_000, "ADMIN", 1, 42) + "x";
        MockServerWebExchange ex = exchange(MockServerHttpRequest
                .method(HttpMethod.GET, "http://localhost/api/v1/fleet/vehicles")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tampered)
                .build());
        GatewayFilterChain chain = mock(GatewayFilterChain.class);

        jwtFilter.filter(ex, chain).block();

        verify(chain, never()).filter(any());
        assertThat(ex.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void enTeteXCompanyIdClientSupprime() {
        MockServerWebExchange ex = exchange(MockServerHttpRequest
                .method(HttpMethod.GET, "http://localhost/api/v1/fleet/vehicles")
                .header("X-Company-Id", "999")
                .header("X-User-Role", "ADMIN")
                .header("X-Internal-Token", "faux")
                .build());
        GatewayFilterChain chain = mock(GatewayFilterChain.class);
        when(chain.filter(any())).thenReturn(Mono.empty());

        stripFilter.filter(ex, chain).block();

        org.mockito.ArgumentCaptor<ServerWebExchange> captor =
                org.mockito.ArgumentCaptor.forClass(ServerWebExchange.class);
        verify(chain).filter(captor.capture());
        HttpHeaders cleaned = captor.getValue().getRequest().getHeaders();
        assertThat(cleaned.getFirst("X-Company-Id")).isNull();
        assertThat(cleaned.getFirst("X-User-Role")).isNull();
        assertThat(cleaned.getFirst("X-Internal-Token")).isNull();
    }

    @Test
    void ecritureFleetRoleDriverRefuse403() {
        MockServerWebExchange ex = exchange(MockServerHttpRequest
                .method(HttpMethod.POST, "http://localhost/api/v1/fleet/vehicles")
                .header("X-User-Role", "DRIVER")
                .build());
        GatewayFilterChain chain = mock(GatewayFilterChain.class);

        roleFilter.filter(ex, chain).block();

        verify(chain, never()).filter(any());
        assertThat(ex.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void ecritureFleetRoleAdminPasse() {
        MockServerWebExchange ex = exchange(MockServerHttpRequest
                .method(HttpMethod.POST, "http://localhost/api/v1/fleet/vehicles")
                .header("X-User-Role", "ADMIN")
                .build());
        GatewayFilterChain chain = mock(GatewayFilterChain.class);
        when(chain.filter(any())).thenReturn(Mono.empty());

        roleFilter.filter(ex, chain).block();

        verify(chain).filter(any());
    }

    @Test
    void lectureFleetRoleDriverPasse() {
        MockServerWebExchange ex = exchange(MockServerHttpRequest
                .method(HttpMethod.GET, "http://localhost/api/v1/fleet/vehicles")
                .header("X-User-Role", "DRIVER")
                .build());
        GatewayFilterChain chain = mock(GatewayFilterChain.class);
        when(chain.filter(any())).thenReturn(Mono.empty());

        roleFilter.filter(ex, chain).block();

        verify(chain).filter(any());
    }
}
