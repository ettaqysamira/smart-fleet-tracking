package ma.emsi.smartfleet.auth.web.dto;

import ma.emsi.smartfleet.auth.domain.Role;

/** Réponse émettant un paire de tokens. */
public record TokenResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        Role role,
        Long companyId,
        long expiresIn) {
}