package ma.emsi.smartfleet.fleet.security;

import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;

/**
 * Instancie l'authentification Spring Security à partir des en-têtes d'identité
 * posés par la Gateway (X-User-Id, X-User-Role). Ces en-têtes sont fiables : la
 * Gateway les supprime des requêtes clients et les réinjecte uniquement après
 * validation du JWT. Le rôle porté détermine les droits côté service.
 */
public class GatewayUserFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain chain)
            throws ServletException, IOException {
        String userIdHeader = request.getHeader("X-User-Id");
        String role = request.getHeader("X-User-Role");
        try {
            if (userIdHeader != null && !userIdHeader.isBlank()) {
                List<SimpleGrantedAuthority> authorities = role != null && !role.isBlank()
                        ? List.of(new SimpleGrantedAuthority("ROLE_" + role))
                        : List.of();
                UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                        Long.valueOf(userIdHeader), null, authorities);
                SecurityContextHolder.getContext().setAuthentication(auth);
            }
            chain.doFilter(request, response);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}