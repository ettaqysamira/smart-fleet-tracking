package ma.emsi.smartfleet.fleet.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** Requête conducteur. */
public record DriverRequest(
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @Email String email,
        @Size(max = 30) String phone,
        LocalDate hireDate) {
}