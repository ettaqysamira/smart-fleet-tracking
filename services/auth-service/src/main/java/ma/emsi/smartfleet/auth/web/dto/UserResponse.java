package ma.emsi.smartfleet.auth.web.dto;

import ma.emsi.smartfleet.auth.domain.Role;
import ma.emsi.smartfleet.auth.domain.UserAccount;

/** Réponse utilisateur (sensible à l'entreprise). */
public record UserResponse(
        Long id,
        Long companyId,
        String email,
        String firstName,
        String lastName,
        Role role,
        boolean enabled) {

    public static UserResponse from(UserAccount u) {
        return new UserResponse(
                u.getId(), u.getCompanyId(), u.getEmail(), u.getFirstName(),
                u.getLastName(), u.getRole(), u.isEnabled());
    }
}