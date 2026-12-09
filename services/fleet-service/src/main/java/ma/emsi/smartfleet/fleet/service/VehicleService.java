package ma.emsi.smartfleet.fleet.service;

import ma.emsi.smartfleet.fleet.domain.Vehicle;
import ma.emsi.smartfleet.fleet.domain.VehicleStatus;
import ma.emsi.smartfleet.fleet.event.FleetEventPublisher;
import ma.emsi.smartfleet.fleet.event.FleetEvents;
import ma.emsi.smartfleet.fleet.repository.AssignmentRepository;
import ma.emsi.smartfleet.fleet.repository.VehicleRepository;
import ma.emsi.smartfleet.fleet.security.CompanyContext;
import ma.emsi.smartfleet.fleet.security.CompanyScoped;
import ma.emsi.smartfleet.fleet.security.AuthContext;
import ma.emsi.smartfleet.fleet.web.dto.VehicleRequest;
import ma.emsi.smartfleet.fleet.web.dto.VehicleResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/** Gestion des véhicules (matricule unique par entreprise, statuts, archivage, recherche). */
@Service
@CompanyScoped
public class VehicleService {

    private final VehicleRepository vehicles;
    private final AssignmentRepository assignments;
    private final FleetEventPublisher events;

    public VehicleService(VehicleRepository vehicles,
                          AssignmentRepository assignments,
                          FleetEventPublisher events) {
        this.vehicles = vehicles;
        this.assignments = assignments;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<VehicleResponse> list(VehicleStatus status, String q) {
        Long companyId = CompanyContext.require();
        List<Vehicle> result;
        if (q != null && !q.isBlank()) {
            result = vehicles.searchByCompanyId(companyId, q.toLowerCase());
        } else if (status != null) {
            result = vehicles.findByCompanyIdAndStatus(companyId, status);
        } else {
            result = vehicles.findAll().stream()
                    .filter(v -> v.getCompanyId().equals(companyId)).toList();
        }
        return result.stream().map(VehicleResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public VehicleResponse get(Long id) {
        return VehicleResponse.from(scoped(id));
    }

    @Transactional
    public VehicleResponse create(VehicleRequest req) {
        AuthContext.requireAdminOrDispatcher();
        Long companyId = CompanyContext.require();
        if (vehicles.existsByCompanyIdAndRegistration(companyId, req.registration())) {
            throw new ConflictException("Matricule déjà utilisé dans l'entreprise");
        }
        Vehicle v = new Vehicle(companyId, req.registration(), req.brand(), req.model(),
                req.year(), VehicleStatus.ACTIVE, req.profileId(), req.deviceId());
        Vehicle saved = vehicles.save(v);
        events.vehicleCreated(new FleetEvents.VehicleCreated(saved.getId(), companyId, saved.getRegistration()));
        return VehicleResponse.from(saved);
    }

    @Transactional
    public VehicleResponse update(Long id, VehicleRequest req) {
        AuthContext.requireAdminOrDispatcher();
        Vehicle v = scoped(id);
        if (!v.getRegistration().equals(req.registration())
                && vehicles.existsByCompanyIdAndRegistration(v.getCompanyId(), req.registration())) {
            throw new ConflictException("Matricule déjà utilisé dans l'entreprise");
        }
        v.setRegistration(req.registration());
        v.setBrand(req.brand());
        v.setModel(req.model());
        v.setYear(req.year());
        v.setProfileId(req.profileId());
        v.setDeviceId(req.deviceId());
        v.setUpdatedAt(Instant.now());
        return VehicleResponse.from(v);
    }

    @Transactional
    public VehicleResponse changeStatus(Long id, VehicleStatus status) {
        AuthContext.requireAdminOrDispatcher();
        Vehicle v = scoped(id);
        if (status == VehicleStatus.ARCHIVED) {
            boolean hasActive = assignments.findAll().stream()
                    .anyMatch(a -> a.getCompanyId().equals(v.getCompanyId())
                            && a.getVehicleId().equals(id) && a.isActiveAt(Instant.now()));
            if (hasActive) {
                throw new ConflictException("Véhicule affecté : archivage impossible (RG2)");
            }
        }
        v.setStatus(status);
        v.setUpdatedAt(Instant.now());
        events.vehicleStatusChanged(new FleetEvents.VehicleStatusChanged(id, v.getCompanyId(), status));
        return VehicleResponse.from(v);
    }

    @Transactional
    public void archive(Long id) {
        AuthContext.requireAdminOrDispatcher();
        changeStatus(id, VehicleStatus.ARCHIVED);
    }

    private Vehicle scoped(Long id) {
        Long companyId = CompanyContext.require();
        return vehicles.findById(id)
                .filter(v -> v.getCompanyId().equals(companyId))
                .orElseThrow(() -> new NotFoundException("Véhicule introuvable"));
    }
}
