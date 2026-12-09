package ma.emsi.smartfleet.auth.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Demande de lien de réinitialisation (entreprise + email du compte). */
public record ForgotPasswordRequest(
        @NotNull Long companyId,
        @NotBlank @Email String email) {
}