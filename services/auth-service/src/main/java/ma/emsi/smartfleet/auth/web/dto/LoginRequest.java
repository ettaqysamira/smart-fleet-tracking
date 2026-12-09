package ma.emsi.smartfleet.auth.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Requête de connexion (authentification par email + mot de passe). */
public record LoginRequest(
        @Email @NotBlank String email,
        @NotBlank String password,
        Long companyId) {
}