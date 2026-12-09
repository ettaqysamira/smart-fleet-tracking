package ma.emsi.smartfleet.auth.security;

import ma.emsi.smartfleet.auth.domain.Role;

/** Principal authentifié porté par le contexte de sécurité. */
public record AuthUser(Long userId, Long companyId, String email, Role role) {
}