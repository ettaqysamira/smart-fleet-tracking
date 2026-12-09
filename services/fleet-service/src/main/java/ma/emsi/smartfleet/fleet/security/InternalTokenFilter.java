package ma.emsi.smartfleet.fleet.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.lang.NonNull;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Filtre central : vérifie le jeton interne partagé (X-Internal-Token) avant de
 * faire confiance à X-Company-Id. Tout appel /api/v1/** sans X-Internal-Token valide
 * → 401. Le jeton est posé par la Gateway ; les services ne sont pas appelés
 * directement (ports retirés du docker-compose).
 */
public class InternalTokenFilter extends OncePerRequestFilter {

    private final String internalToken;
    private final boolean bypass;

    public InternalTokenFilter(String internalToken, boolean bypass) {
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