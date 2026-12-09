package ma.emsi.smartfleet.auth.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Requête de création/mise à jour d'un utilisateur. */
public record UserRequest(
        @Email @NotBlank String email,
        String password,
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @NotBlank String role) {
}