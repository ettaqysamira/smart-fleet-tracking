package ma.emsi.smartfleet.mission.service;

import ma.emsi.smartfleet.mission.client.FleetClient;
import ma.emsi.smartfleet.mission.client.FleetProfileDto;
import ma.emsi.smartfleet.mission.client.FleetVehicleDto;
import ma.emsi.smartfleet.mission.client.RoutingClient;
import ma.emsi.smartfleet.mission.domain.Mission;
import ma.emsi.smartfleet.mission.domain.MissionAudit;
import ma.emsi.smartfleet.mission.domain.MissionStatus;
import ma.emsi.smartfleet.mission.domain.MissionStop;
import ma.emsi.smartfleet.mission.domain.ProofOfDelivery;
import ma.emsi.smartfleet.mission.event.MissionEventPublisher;
import ma.emsi.smartfleet.mission.repository.MissionAuditRepository;
import ma.emsi.smartfleet.mission.repository.MissionRepository;
import ma.emsi.smartfleet.mission.repository.MissionStopRepository;
import ma.emsi.smartfleet.mission.service.MissionService.CreateMissionRequest;
import ma.emsi.smartfleet.mission.service.MissionService.StopRequest;
import ma.emsi.smartfleet.mission.web.dto.ProofRequest;
import ma.emsi.smartfleet.mission.security.AuthContext;
import ma.emsi.smartfleet.mission.security.CompanyContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/** Tests de la machine à états, des contrôles de compatibilité et des rôles. */
class MissionServiceTest {

    private MissionRepository missions;
    private FleetClient fleet;
    private RoutingClient routing;
    private MinioService minio;
    private MissionEventPublisher events;
    private MissionService service;

    @BeforeEach
    void setUp() {
        missions = mock(MissionRepository.class);
        fleet = mock(FleetClient.class);
        routing = mock(RoutingClient.class);
        minio = mock(MinioService.class);
        events = mock(MissionEventPublisher.class);

        MissionStopRepository stops = mock(MissionStopRepository.class);
        MissionAuditRepository audits = mock(MissionAuditRepository.class);
        var proofs = mock(ma.emsi.smartfleet.mission.repository.ProofOfDeliveryRepository.class);

        service = new MissionService(missions, mock(ma.emsi.smartfleet.mission.repository.ShipmentRepository.class),
                stops, mock(ma.emsi.smartfleet.mission.repository.MissionStatusHistoryRepository.class),
                audits, proofs, fleet, routing, events, minio);

        CompanyContext.set(1L);
    }

    @BeforeEach
    void security() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(100L, null,
                        List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
    }

    @AfterEach
    void tearDown() {
        CompanyContext.clear();
        SecurityContextHolder.clearContext();
    }

    private MissionService withDriver(String role) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(1L, null,
                        List.of(new SimpleGrantedAuthority("ROLE_" + role))));
        return service;
    }

    private FleetVehicleDto vehicle(String status) {
        return new FleetVehicleDto(1L, 1L, "12345 AB 20", status, 1L);
    }

    private FleetProfileDto profile(int payloadKg) {
        return new FleetProfileDto(40000, 400, 255, 1650, payloadKg, 32.5);
    }

    private CreateMissionRequest request(Long driverId, Long vehicleId,
                                         Integer cargoWeightKg, Instant start) {
        List<StopRequest> stops = List.of(
                new StopRequest(1, MissionStop.Type.CHARGEUR, "Derb Omar", 33.6285, -7.6050, start),
                new StopRequest(2, MissionStop.Type.LIVRAISON, "EMSI Roudani", 33.5690, -7.5850,
                        start.plusSeconds(4 * 3600)));
        return new CreateMissionRequest("MIS-TEST-1", null, driverId, vehicleId,
                "Derb Omar", 33.6285, -7.6050, "EMSI Roudani", 33.5690, -7.5850,
                "Ciment en vrac", cargoWeightKg, stops);
    }

    @Test
    void createValide() {
        when(fleet.getVehicle(1L, 1L)).thenReturn(Optional.of(vehicle("ACTIVE")));
        when(fleet.getProfile(1L, 1L)).thenReturn(Optional.of(profile(26000)));
        when(fleet.getDriver(1L, 1L)).thenReturn(Optional.of(new ma.emsi.smartfleet.mission.client.FleetDriverDto(1L)));
        when(missions.existsByCompanyIdAndReference(1L, "MIS-TEST-1")).thenReturn(false);
        when(missions.findByCompanyIdAndDriverId(1L, 1L)).thenReturn(List.of());
        when(missions.save(any(Mission.class))).thenAnswer(inv -> inv.getArgument(0));

        Mission m = service.createMission(request(1L, 1L, 24000,
                Instant.parse("2025-06-01T06:00:00Z")));

        assertThat(m.getStatus()).isEqualTo(MissionStatus.BROUILLON);
        assertThat(m.getReference()).isEqualTo("MIS-TEST-1");
        verify(events, never()).missionStatusChanged(any());
    }

    @Test
    void rg2_refuseVehiculeMaintenance() {
        when(fleet.getVehicle(8L, 1L)).thenReturn(Optional.of(vehicle("MAINTENANCE")));
        when(missions.existsByCompanyIdAndReference(1L, "MIS-TEST-2")).thenReturn(false);

        assertThatThrownBy(() -> service.createMission(request(1L, 8L, 24000,
                Instant.parse("2025-06-01T06:00:00Z"))))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("RG2");
    }

    @Test
    void rg1_conducteurDejaAffecte() {
        when(fleet.getVehicle(1L, 1L)).thenReturn(Optional.of(vehicle("ACTIVE")));
        when(fleet.getProfile(1L, 1L)).thenReturn(Optional.of(profile(26000)));
        when(fleet.getDriver(1L, 1L)).thenReturn(Optional.of(new FleetDriverDto(1L)));
        when(missions.existsByCompanyIdAndReference(1L, "MIS-TEST-3")).thenReturn(false);
        Mission occupee = new Mission(1L, "MIS-X", null, 1L, 1L, "A", 33.6, -7.6,
                "B", 33.7, -7.5, "c", 1000, "dispatcher");
        occupee.setStatus(MissionStatus.ASSIGNÉE);
        when(missions.findByCompanyIdAndDriverId(1L, 1L)).thenReturn(List.of(occupee));

        assertThatThrownBy(() -> service.createMission(request(1L, 1L, 24000,
                Instant.parse("2025-06-02T06:00:00Z"))))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("RG1");
    }

    @Test
    void chargeIncompatible() {
        when(fleet.getVehicle(1L, 1L)).thenReturn(Optional.of(vehicle("ACTIVE")));
        when(fleet.getProfile(1L, 1L)).thenReturn(Optional.of(profile(10000)));
        when(missions.existsByCompanyIdAndReference(1L, "MIS-TEST-4")).thenReturn(false);
        when(missions.findByCompanyIdAndDriverId(1L, 1L)).thenReturn(List.of());

        assertThatThrownBy(() -> service.createMission(request(1L, 1L, 24000,
                Instant.parse("2025-06-01T06:00:00Z"))))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("incompatible");
    }

    @Test
    void validatePublieMission() {
        Mission m = new Mission(1L, "MIS-V", null, 1L, 1L, "A", 33.6, -7.6,
                "B", 33.7, -7.5, "c", 1000, "dispatcher");
        m.setStatus(MissionStatus.BROUILLON);
        when(missions.findByIdAndCompanyId(1L, 1L)).thenReturn(Optional.of(m));
        when(missions.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Mission updated = service.validate(1L);

        assertThat(updated.getStatus()).isEqualTo(MissionStatus.ASSIGNÉE);
        var h = (MissionStatusHistory) null; // vérification via repository mock plus bas
        verify(events).missionStatusChanged(any());
    }

    @Test
    void validateInterditHorsBrouillon() {
        Mission m = new Mission(1L, "MIS-V2", null, 1L, 1L, "A", 33.6, -7.6,
                "B", 33.7, -7.5, "c", 1000, "dispatcher");
        m.setStatus(MissionStatus.ASSIGNÉE);
        when(missions.findByIdAndCompanyId(2L, 1L)).thenReturn(Optional.of(m));

        assertThatThrownBy(() -> service.validate(2L))
                .isInstanceOf(InvalidTransitionException.class);
    }

    @Test
    void startReserveAuChauffeurAssigne() {
        Mission m = new Mission(1L, "MIS-S", null, 1L, 1L, "A", 33.6, -7.6,
                "B", 33.7, -7.5, "c", 1000, "dispatcher");
        m.setStatus(MissionStatus.ASSIGNÉE);
        when(missions.findByIdAndCompanyId(1L, 1L)).thenReturn(Optional.of(m));
        when(missions.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(missions.findByCompanyIdAndDriverId(1L, 1L)).thenReturn(List.of());

        Mission started = withDriver("DRIVER").start(1L);

        assertThat(started.getStatus()).isEqualTo(MissionStatus.EN_COURS);
        assertThat(started.getStartedAt()).isNotNull();
    }

    @Test
    void startRefuseAutreChauffeur() {
        Mission m = new Mission(1L, "MIS-S2", null, 2L, 1L, "A", 33.6, -7.6,
                "B", 33.7, -7.5, "c", 1000, "dispatcher");
        m.setStatus(MissionStatus.ASSIGNÉE);
        when(missions.findByIdAndCompanyId(1L, 1L)).thenReturn(Optional.of(m));

        assertThatThrownBy(() -> withDriver("DRIVER").start(1L))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void completeRequiertPreuve() {
        Mission m = new Mission(1L, "MIS-C", null, 1L, 1L, "A", 33.6, -7.6,
                "B", 33.7, -7.5, "c", 1000, "driver");
        m.setStatus(MissionStatus.EN_COURS);
        when(missions.findByIdAndCompanyId(1L, 1L)).thenReturn(Optional.of(m));
        var proofs = mock(ma.emsi.smartfleet.mission.repository.ProofOfDeliveryRepository.class);
        when(proofs.findByMissionId(1L)).thenReturn(Optional.empty());
        var svc = new MissionService(missions, mock(ma.emsi.smartfleet.mission.repository.ShipmentRepository.class),
                mock(MissionStopRepository.class),
                mock(ma.emsi.smartfleet.mission.repository.MissionStatusHistoryRepository.class),
                mock(MissionAuditRepository.class), proofs, fleet, routing, events, minio);

        assertThatThrownBy(() -> svc.complete(1L))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Preuve");
    }
}
