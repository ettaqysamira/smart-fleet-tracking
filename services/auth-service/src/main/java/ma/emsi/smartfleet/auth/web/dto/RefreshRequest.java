package ma.emsi.smartfleet.auth.web.dto;

import jakarta.validation.constraints.NotBlank;

/** Requête de rafraîchissement du token d'accès. */
public record RefreshRequest(@NotBlank String refreshToken) {
}