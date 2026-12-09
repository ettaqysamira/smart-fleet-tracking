package ma.emsi.smartfleet.tracking.security;

import org.springframework.lang.NonNull;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Lit le header X-Company-Id (posé par la Gateway depuis le JWT) et l'injecte dans
 * CompanyContext. Toute route /api/v1/tracking/** sans header → 401.
 */
public class CompanyHeaderFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain chain)
            throws ServletException, IOException {
        if (request.getRequestURI().startsWith("/api/v1/tracking")) {
            String header = request.getHeader("X-Company-Id");
            if (header == null || header.isBlank()) {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setContentType("application/problem+json");
                response.getWriter().write(
                        "{\"type\":\"about:blank\",\"title\":\"Header X-Company-Id requis\",\"status\":401}");
                return;
            }
            try {
                CompanyContext.set(Long.valueOf(header));
            } catch (NumberFormatException e) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                response.setContentType("application/problem+json");
                response.getWriter().write(
                        "{\"type\":\"about:blank\",\"title\":\"X-Company-Id invalide\",\"status\":400}");
                return;
            }
        }
        try {
            chain.doFilter(request, response);
        } finally {
            CompanyContext.clear();
        }
    }
}