package ma.emsi.smartfleet.fleet.service;

import ma.emsi.smartfleet.fleet.domain.Assignment;
import ma.emsi.smartfleet.fleet.domain.Vehicle;
import ma.emsi.smartfleet.fleet.domain.VehicleStatus;
import ma.emsi.smartfleet.fleet.event.FleetEventPublisher;
import ma.emsi.smartfleet.fleet.event.FleetEvents;
import ma.emsi.smartfleet.fleet.repository.AssignmentRepository;
import ma.emsi.smartfleet.fleet.repository.DriverRepository;
import ma.emsi.smartfleet.fleet.repository.VehicleRepository;
import ma.emsi.smartfleet.fleet.security.CompanyContext;
import ma.emsi.smartfleet.fleet.security.CompanyScoped;
import ma.emsi.smartfleet.fleet.security.AuthContext;
import ma.emsi.smartfleet.fleet.web.dto.AssignmentRequest;
import ma.emsi.smartfleet.fleet.web.dto.AssignmentResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/** Affectations conducteur ↔ véhicule (RG1 : jamais deux véhicules en même temps). */
@Service
@CompanyScoped
public class AssignmentService {

    private final AssignmentRepository assignments;
    private final DriverRepository drivers;
    private final VehicleRepository vehicles;
    private final FleetEventPublisher events;

    public AssignmentService(AssignmentRepository assignments,
                             DriverRepository drivers,
                             VehicleRepository vehicles,
                             FleetEventPublisher events) {
        this.assignments = assignments;
        this.drivers = drivers;
        this.vehicles = vehicles;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<AssignmentResponse> list(Long driverId) {
        Long companyId = CompanyContext.require();
        return assignments.findByCompanyIdAndDriverId(companyId, driverId).stream()
                .map(AssignmentResponse::from).toList();
    }

    @Transactional
    public AssignmentResponse assign(AssignmentRequest req) {
        AuthContext.requireAdminOrDispatcher();
        Long companyId = CompanyContext.require();
        Instant start = req.startAt();
        Instant end = req.endAt();

        if (drivers.findById(req.driverId()).filter(d -> d.getCompanyId().equals(companyId)).isEmpty()) {
            throw new NotFoundException("Conducteur introuvable");
        }
        Vehicle vehicle = vehicles.findById(req.vehicleId())
                .filter(v -> v.getCompanyId().equals(companyId))
                .orElseThrow(() -> new NotFoundException("Véhicule introuvable"));

        // RG2 : un camion en maintenance (ou archivé) ne reçoit pas de mission.
        if (vehicle.getStatus() != VehicleStatus.ACTIVE) {
            throw new ConflictException("Véhicule non disponible (statut " + vehicle.getStatus() + ")");
        }

        // RG1 : le conducteur ne peut être affecté à deux véhicules sur la même période.
        if (!assignments.findOverlappingForDriver(companyId, req.driverId(), start, end).isEmpty()) {
            throw new ConflictException("Conducteur déjà affecté sur ce créneau (RG1)");
        }
        // RG1 (côté véhicule) : pas de double affectation du même véhicule.
        if (!assignments.findOverlappingForVehicle(companyId, req.vehicleId(), start, end).isEmpty()) {
            throw new ConflictException("Véhicule déjà affecté sur ce créneau (RG1)");
        }

        Assignment a = assignments.save(new Assignment(companyId, req.driverId(), req.vehicleId(), start, end));
        events.assignmentChanged(new FleetEvents.AssignmentChanged(
                a.getId(), companyId, a.getDriverId(), a.getVehicleId(), "created"));
        return AssignmentResponse.from(a);
    }

    @Transactional
    public AssignmentResponse end(Long id) {
        AuthContext.requireAdminOrDispatcher();
        Long companyId = CompanyContext.require();
        Assignment a = assignments.findById(id)
                .filter(x -> x.getCompanyId().equals(companyId))
                .orElseThrow(() -> new NotFoundException("Affectation introuvable"));
        a.setEndAt(Instant.now());
        events.assignmentChanged(new FleetEvents.AssignmentChanged(
                a.getId(), companyId, a.getDriverId(), a.getVehicleId(), "ended"));
        return AssignmentResponse.from(a);
    }
}
