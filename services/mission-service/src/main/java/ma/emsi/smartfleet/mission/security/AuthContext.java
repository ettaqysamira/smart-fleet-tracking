package ma.emsi.smartfleet.mission.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** Droits côté service dérivés du JWT (propagé par la Gateway en X-User-Role). */
public final class AuthContext {

    private AuthContext() {
    }

    public static boolean isAdminOrDispatcher() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getAuthorities() == null) {
            return false;
        }
        return auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority())
                        || "ROLE_DISPATCHER".equals(a.getAuthority()));
    }

    public static boolean isDriver() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getAuthorities() == null) {
            return false;
        }
        return auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_DRIVER".equals(a.getAuthority()));
    }

    public static Long userId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof Number)) {
            return null;
        }
        return ((Number) auth.getPrincipal()).longValue();
    }

    /** Les opérations d'écriture (création, affectation, validation) sont réservées
     *  aux ADMIN et DISPATCHER. */
    public static void requireAdminOrDispatcher() {
        if (!isAdminOrDispatcher()) {
            throw new AccessDeniedException("Rôle insuffisant : ADMIN ou DISPATCHER requis");
        }
    }

    /** Le démarrage/achèvement d'une mission est réservé au chauffeur assigné. */
    public static void requireDriver() {
        if (!isDriver()) {
            throw new AccessDeniedException("Rôle insuffisant : chauffeur (DRIVER) requis");
        }
    }
}
