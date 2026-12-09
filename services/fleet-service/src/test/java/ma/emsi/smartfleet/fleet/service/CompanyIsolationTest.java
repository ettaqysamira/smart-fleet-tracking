package ma.emsi.smartfleet.fleet.service;

import ma.emsi.smartfleet.fleet.domain.Driver;
import ma.emsi.smartfleet.fleet.repository.DriverLicenseRepository;
import ma.emsi.smartfleet.fleet.repository.DriverRepository;
import ma.emsi.smartfleet.fleet.security.CompanyContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** RG3 : isolation stricte des données entre entreprises. */
class CompanyIsolationTest {

    @AfterEach
    void tearDown() {
        CompanyContext.clear();
    }

    @Test
    void contexteEntrepriseAbsentRefuse() {
        CompanyContext.clear();
        DriverRepository drivers = mock(DriverRepository.class);
        DriverService service = new DriverService(drivers, mock(DriverLicenseRepository.class));
        assertThatThrownBy(service::list).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void vehiculeAutreEntrepriseIntrouvable() {
        CompanyContext.set(1L);
        DriverRepository drivers = mock(DriverRepository.class);
        when(drivers.findById(7L)).thenReturn(Optional.of(
                new Driver(2L, "Autre", "Entreprise", "a@b.ma", null, null)));
        DriverService service = new DriverService(drivers, mock(DriverLicenseRepository.class));

        assertThatThrownBy(() -> service.get(7L))
                .isInstanceOf(NotFoundException.class);
    }
}