package ma.emsi.smartfleet.fleet.web.dto;

import ma.emsi.smartfleet.fleet.domain.Driver;

import java.time.LocalDate;

/** Réponse conducteur. */
public record DriverResponse(
        Long id,
        Long companyId,
        String firstName,
        String lastName,
        String email,
        String phone,
        LocalDate hireDate) {

    public static DriverResponse from(Driver d) {
        return new DriverResponse(d.getId(), d.getCompanyId(), d.getFirstName(),
                d.getLastName(), d.getEmail(), d.getPhone(), d.getHireDate());
    }
}