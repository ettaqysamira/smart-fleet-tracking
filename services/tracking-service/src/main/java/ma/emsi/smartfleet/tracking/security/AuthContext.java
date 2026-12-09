package ma.emsi.smartfleet.tracking.security;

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

    /** Gestion des zones et acquittement des alertes : réservés ADMIN/DISPATCHER. */
    public static void requireAdminOrDispatcher() {
        if (!isAdminOrDispatcher()) {
            throw new AccessDeniedException("Rôle insuffisant : ADMIN ou DISPATCHER requis pour cette opération");
        }
    }
}