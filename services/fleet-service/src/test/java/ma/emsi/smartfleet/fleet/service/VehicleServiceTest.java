package ma.emsi.smartfleet.fleet.service;

import ma.emsi.smartfleet.fleet.domain.Assignment;
import ma.emsi.smartfleet.fleet.domain.Vehicle;
import ma.emsi.smartfleet.fleet.domain.VehicleStatus;
import ma.emsi.smartfleet.fleet.event.FleetEventPublisher;
import ma.emsi.smartfleet.fleet.repository.AssignmentRepository;
import ma.emsi.smartfleet.fleet.repository.VehicleRepository;
import ma.emsi.smartfleet.fleet.security.CompanyContext;
import ma.emsi.smartfleet.fleet.web.dto.VehicleRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Tests véhicules : unicité matricule, RG2 archivage, événement VehicleCreated. */
class VehicleServiceTest {

    private VehicleRepository vehicles;
    private AssignmentRepository assignments;
    private FleetEventPublisher events;
    private VehicleService service;

    @BeforeEach
    void setUp() {
        vehicles = mock(VehicleRepository.class);
        assignments = mock(AssignmentRepository.class);
        events = mock(FleetEventPublisher.class);
        service = new VehicleService(vehicles, assignments, events);
        CompanyContext.set(1L);
        // Les opérations d'écriture exigent ADMIN/DISPATCHER (RBAC côté service).
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(1L, null,
                        List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
    }

    @AfterEach
    void tearDown() {
        CompanyContext.clear();
        SecurityContextHolder.clearContext();
    }

    @Test
    void matriculeUniqueParEntreprise() {
        when(vehicles.existsByCompanyIdAndRegistration(1L, "12345 AB 20")).thenReturn(true);
        VehicleRequest req = new VehicleRequest("12345 AB 20", "Mercedes", "Actros", 2021, 1L, null);

        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Matricule");
    }

    @Test
    void creationPublieVehicleCreated() {
        when(vehicles.existsByCompanyIdAndRegistration(anyLong(), anyString())).thenReturn(false);
        when(vehicles.save(any())).thenAnswer(inv -> inv.getArgument(0));
        VehicleRequest req = new VehicleRequest("99999 ZZ 20", "Volvo", "FH", 2022, 1L, null);

        service.create(req);
        verify(events, times(1)).vehicleCreated(any());
    }

    @Test
    void rg2_archivageRefuseSiAffectationActive() {
        Vehicle v = new Vehicle(1L, "12345 AB 20", "Mercedes", "Actros", 2021,
                VehicleStatus.ACTIVE, 1L, null);
        when(vehicles.findById(5L)).thenReturn(Optional.of(v));
        Assignment active = new Assignment(1L, 10L, 5L,
                Instant.now().minusSeconds(3600), null);
        when(assignments.findAll()).thenReturn(List.of(active));

        assertThatThrownBy(() -> service.archive(5L))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("RG2");
    }
}