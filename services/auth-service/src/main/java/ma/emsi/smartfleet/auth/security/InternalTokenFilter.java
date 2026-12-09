package ma.emsi.smartfleet.auth.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.lang.NonNull;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Vérifie le jeton interne partagé (X-Internal-Token) sur /api/v1/** : les services
 * ne font confiance à X-Company-Id / X-User-Id que si la requête vient de la Gateway.
 * Désactivé par le profil dev-direct (bypass-internal-token=true) pour le débogage.
 */
public class InternalTokenFilter extends OncePerRequestFilter {

    private final String internalToken;
    private final boolean bypass;

    public InternalTokenFilter(@Value("${smartfleet.security.internal-token}") String internalToken,
                               @Value("${smartfleet.security.bypass-internal-token:false}") boolean bypass) {
        this.internalToken = internalToken;
        this.bypass = bypass;
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain chain)
            throws ServletException, IOException {
        if (!bypass && request.getRequestURI().startsWith("/api/v1")) {
            String token = request.getHeader("X-Internal-Token");
            if (token == null || !token.equals(internalToken)) {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setContentType("application/problem+json");
                response.getWriter().write("{\"type\":\"about:blank\",\"title\":\"Jeton interne requis\",\"status\":401}");
                return;
            }
        }
        chain.doFilter(request, response);
    }
}