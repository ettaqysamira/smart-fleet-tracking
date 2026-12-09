package ma.emsi.smartfleet.fleet.service;

import ma.emsi.smartfleet.fleet.domain.Driver;
import ma.emsi.smartfleet.fleet.domain.Vehicle;
import ma.emsi.smartfleet.fleet.domain.VehicleStatus;
import ma.emsi.smartfleet.fleet.event.FleetEventPublisher;
import ma.emsi.smartfleet.fleet.repository.AssignmentRepository;
import ma.emsi.smartfleet.fleet.repository.DriverRepository;
import ma.emsi.smartfleet.fleet.repository.VehicleRepository;
import ma.emsi.smartfleet.fleet.security.CompanyContext;
import ma.emsi.smartfleet.fleet.web.dto.AssignmentRequest;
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

/** Tests des règles RG1 (affectation) et RG2 (maintenance). */
class AssignmentServiceTest {

    private AssignmentRepository assignments;
    private DriverRepository drivers;
    private VehicleRepository vehicles;
    private FleetEventPublisher events;
    private AssignmentService service;

    @BeforeEach
    void setUp() {
        assignments = mock(AssignmentRepository.class);
        drivers = mock(DriverRepository.class);
        vehicles = mock(VehicleRepository.class);
        events = mock(FleetEventPublisher.class);
        service = new AssignmentService(assignments, drivers, vehicles, events);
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

    private Driver driver() {
        return new Driver(1L, "Youssef", "Alami", "y@acme.ma", "+212600000101", null);
    }

    private Vehicle vehicle(VehicleStatus status) {
        return new Vehicle(1L, "12345 AB 20", "Mercedes", "Actros", 2021, status, 1L, null);
    }

    @Test
    void rg1_refuseDeuxVehiculesEnMemeTemps() {
        when(drivers.findById(10L)).thenReturn(Optional.of(driver()));
        when(vehicles.findById(20L)).thenReturn(Optional.of(vehicle(VehicleStatus.ACTIVE)));
        when(assignments.findOverlappingForDriver(eq(1L), eq(10L), any(), any()))
                .thenReturn(List.of(mock(ma.emsi.smartfleet.fleet.domain.Assignment.class)));

        AssignmentRequest req = new AssignmentRequest(10L, 20L,
                Instant.parse("2025-06-01T08:00:00Z"), null);

        assertThatThrownBy(() -> service.assign(req))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("RG1");
        verify(events, never()).assignmentChanged(any());
    }

    @Test
    void rg2_refuseVehiculeEnMaintenance() {
        when(drivers.findById(10L)).thenReturn(Optional.of(driver()));
        when(vehicles.findById(20L)).thenReturn(Optional.of(vehicle(VehicleStatus.MAINTENANCE)));

        AssignmentRequest req = new AssignmentRequest(10L, 20L,
                Instant.parse("2025-06-01T08:00:00Z"), null);

        assertThatThrownBy(() -> service.assign(req))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("maintenance");
    }

    @Test
    void affectationValidePublieEvenement() {
        when(drivers.findById(10L)).thenReturn(Optional.of(driver()));
        when(vehicles.findById(20L)).thenReturn(Optional.of(vehicle(VehicleStatus.ACTIVE)));
        when(assignments.findOverlappingForDriver(anyLong(), anyLong(), any(), any())).thenReturn(List.of());
        when(assignments.findOverlappingForVehicle(anyLong(), anyLong(), any(), any())).thenReturn(List.of());
        when(assignments.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AssignmentRequest req = new AssignmentRequest(10L, 20L,
                Instant.parse("2025-06-01T08:00:00Z"), null);

        service.assign(req);
        verify(events, times(1)).assignmentChanged(any());
    }
}