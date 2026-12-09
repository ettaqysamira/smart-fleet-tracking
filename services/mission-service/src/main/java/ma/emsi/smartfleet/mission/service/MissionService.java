package ma.emsi.smartfleet.mission.service;

import ma.emsi.smartfleet.mission.client.FleetClient;
import ma.emsi.smartfleet.mission.client.FleetProfileDto;
import ma.emsi.smartfleet.mission.client.FleetVehicleDto;
import ma.emsi.smartfleet.mission.client.RoutingClient;
import ma.emsi.smartfleet.mission.domain.Mission;
import ma.emsi.smartfleet.mission.domain.MissionAudit;
import ma.emsi.smartfleet.mission.domain.MissionStatus;
import ma.emsi.smartfleet.mission.domain.MissionStatusHistory;
import ma.emsi.smartfleet.mission.domain.MissionStop;
import ma.emsi.smartfleet.mission.domain.ProofOfDelivery;
import ma.emsi.smartfleet.mission.domain.Shipment;
import ma.emsi.smartfleet.mission.domain.ShipmentStatus;
import ma.emsi.smartfleet.mission.event.MissionEventPublisher;
import ma.emsi.smartfleet.mission.event.MissionEvents;
import ma.emsi.smartfleet.mission.repository.MissionAuditRepository;
import ma.emsi.smartfleet.mission.repository.MissionRepository;
import ma.emsi.smartfleet.mission.repository.MissionStatusHistoryRepository;
import ma.emsi.smartfleet.mission.repository.MissionStopRepository;
import ma.emsi.smartfleet.mission.repository.ProofOfDeliveryRepository;
import ma.emsi.smartfleet.mission.repository.ShipmentRepository;
import ma.emsi.smartfleet.mission.security.AuthContext;
import ma.emsi.smartfleet.mission.security.CompanyContext;
import ma.emsi.smartfleet.mission.web.dto.MissionResponse;
import ma.emsi.smartfleet.mission.web.dto.ProofRequest;
import ma.emsi.smartfleet.mission.web.dto.ProofResponse;
import ma.emsi.smartfleet.mission.web.dto.ShipmentResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/** MissionService — machine à états, affectation chauffeur/camion, contrôles
 *  de compatibilité charge/gabarit (fleet-service), recommandations
 *  routing-ai-service, preuves de livraison et audit de chaque modification. */
@Service
@ma.emsi.smartfleet.mission.security.CompanyScoped
public class MissionService {

    // ==== Dépendances ====
    private final MissionRepository missionRepository;
    private final ShipmentRepository shipmentRepository;
    private final MissionStopRepository stopRepository;
    private final MissionStatusHistoryRepository historyRepository;
    private final MissionAuditRepository auditRepository;
    private final ProofOfDeliveryRepository proofRepository;
    private final FleetClient fleetClient;
    private final RoutingClient routingClient;
    private final MissionEventPublisher eventPublisher;
    private final MinioService minioService;

    // ==== DTO de requête ====
    public record StopRequest(Integer seq, MissionStop.Type type, String locationName,
                               Double lat, Double lon, Instant plannedAt) {
    }

    public record CreateMissionRequest(String reference, Long shipmentId, Long driverId, Long vehicleId,
                                       String originName, Double originLat, Double originLon,
                                       String destName, Double destLat, Double destLon,
                                       String cargoDescription, Integer cargoWeightKg,
                                       List<StopRequest> stops) {
    }

    public record CreateShipmentRequest(String reference, Long clientId, String originName,
                                        Double originLat, Double originLon,
                                        String destName, Double destLat, Double destLon,
                                        String cargoDescription, Integer cargoWeightKg,
                                        Instant pickupAt, Instant deliveryAt) {
    }

    // ==== Constructeur ====
    public MissionService(MissionRepository missionRepository,
                          ShipmentRepository shipmentRepository,
                          MissionStopRepository stopRepository,
                          MissionStatusHistoryRepository historyRepository,
                          MissionAuditRepository auditRepository,
                          ProofOfDeliveryRepository proofRepository,
                          FleetClient fleetClient,
                          RoutingClient routingClient,
                          MissionEventPublisher eventPublisher,
                          MinioService minioService) {
        this.missionRepository = missionRepository;
        this.shipmentRepository = shipmentRepository;
        this.stopRepository = stopRepository;
        this.historyRepository = historyRepository;
        this.auditRepository = auditRepository;
        this.proofRepository = proofRepository;
        this.fleetClient = fleetClient;
        this.routingClient = routingClient;
        this.eventPublisher = eventPublisher;
        this.minioService = minioService;
    }

    // ==== Expéditions (collecte et livraison) ====
    @Transactional
    public ShipmentResponse createShipment(CreateShipmentRequest req) {
        Long companyId = CompanyContext.require();
        if (shipmentRepository.existsByCompanyIdAndReference(companyId, req.reference())) {
            throw new ConflictException("Référence d'expédition déjà utilisée : " + req.reference());
        }
        Shipment s = new Shipment(companyId, req.reference(), req.clientId(), req.originName(),
                req.originLat(), req.originLon(), req.destName(), req.destLat(), req.destLon(),
                req.cargoDescription(), req.cargoWeightKg(), req.pickupAt(), req.deliveryAt());
        Shipment saved = shipmentRepository.save(s);
        audit(saved, MissionAudit.Action.CREATED, "reference", null,
                String.valueOf(saved.getId()), currentUser());
        return ShipmentResponse.from(saved);
    }

    @Transactional
    public ShipmentResponse cancelShipment(Long id) {
        Long companyId = CompanyContext.require();
        Shipment s = findShipment(id, companyId);
        if (s.getStatus() != ShipmentStatus.BROUILLON) {
            throw new ConflictException("Une expédition non annulable (statut " + s.getStatus() + ")");
        }
        s.setStatus(ShipmentStatus.ANNULÉE);
        s.setUpdatedAt(Instant.now());
        audit(s, MissionAudit.Action.UPDATED, "status", null, String.valueOf(ShipmentStatus.ANNULÉE), currentUser());
        return ShipmentResponse.from(s);
    }

    // ==== Missions ====
    @Transactional
    public MissionResponse createMission(CreateMissionRequest req) {
        Long companyId = CompanyContext.require();
        if (missionRepository.existsByCompanyIdAndReference(companyId, req.reference())) {
            throw new ConflictException("Référence de mission déjà utilisée : " + req.reference());
        }

        // Le conducteur et le camion sont posés à la création (contrôle RG2 + gabarit).
        FleetVehicleDto vehicle = fleetClient.getVehicle(req.vehicleId(), companyId)
                .orElseThrow(() -> new NotFoundException("Véhicule introuvable : " + req.vehicleId()));
        if (!"ACTIVE".equals(vehicle.status())) {
            throw new ConflictException("Véhicule non disponible (statut " + vehicle.status() + ") — RG2");
        }
        FleetProfileDto profile = fleetClient.getProfile(vehicle.profileId(), companyId)
                .orElseThrow(() -> new NotFoundException("Profil camion introuvable pour le véhicule"));
        checkCompatibility(req.cargoWeightKg(), profile, req);

        fleetClient.getDriver(req.driverId(), companyId)
                .orElseThrow(() -> new NotFoundException("Conducteur introuvable : " + req.driverId()));

        // RG1 : le conducteur ne doit pas être déjà affecté à une autre mission active.
        List<Mission> mine = missionRepository.findByCompanyIdAndDriverId(companyId, req.driverId());
        boolean busy = mine.stream()
                .anyMatch(m -> !m.getStatus().equals(MissionStatus.TERMINÉE));
        if (busy) {
            throw new ConflictException("Conducteur déjà affecté à une mission active (RG1)");
        }

        Mission m = new Mission(companyId, req.reference(), req.shipmentId(), req.driverId(),
                req.vehicleId(), req.originName(), req.originLat(), req.originLon(),
                req.destName(), req.destLat(), req.destLon(),
                req.cargoDescription(), req.cargoWeightKg(), currentUser());
        Mission saved = missionRepository.save(m);

        // Arrêts éventuels
        if (req.stops() != null) {
            int seq = 1;
            for (StopRequest s : req.stops()) {
                stopRepository.save(new MissionStop(saved.getId(), s.seq() != null ? s.seq() : seq,
                        s.type(), s.locationName(), s.lat(), s.lon(), s.plannedAt()));
                seq++;
            }
        }
        audit(saved, MissionAudit.Action.CREATED, "reference", null,
                String.valueOf(saved.getId()), currentUser());
        return MissionResponse.from(saved);
    }

    /** Validation du dispatcher avant publication : BROUILLON → ASSIGNÉE. */
    @Transactional
    public MissionResponse validate(Long id) {
        Long companyId = CompanyContext.require();
        AuthContext.requireAdminOrDispatcher();
        Mission m = findMission(id, companyId);
        if (m.getStatus() != MissionStatus.BROUILLON) {
            throw new InvalidTransitionException("Transition impossible : " + m.getStatus() + " → ASSIGNÉE");
        }
        String previousStatus = m.getStatus().name();
        transition(m, MissionStatus.ASSIGNÉE, "Validation du dispatcher (mission publiée)");
        eventPublisher.missionStatusChanged(new MissionEvents.MissionStatusChanged(
                m.getId(), companyId, previousStatus, MissionStatus.ASSIGNÉE.name(), currentUser()));
        return MissionResponse.from(m);
    }

    /** Démarrage : réservé au chauffeur assigné. */
    @Transactional
    public MissionResponse start(Long id) {
        Long companyId = CompanyContext.require();
        Long user = AuthContext.userId();
        Mission m = findMission(id, companyId);
        if (!MissionStateMachine.canTransition(m.getStatus().name(), "EN_COURS")) {
            throw new InvalidTransitionException("Transition impossible : " + m.getStatus() + " → EN_COURS");
        }
        if (!AuthContext.isDriver() || user == null || user.longValue() != m.getDriverId().longValue()) {
            throw new IllegalStateException("Seul le chauffeur assigné peut démarrer la mission");
        }
        transition(m, MissionStatus.EN_COURS, "Démarrage par le chauffeur assigné");
        m.setStartedAt(Instant.now());
        m.setUpdatedAt(Instant.now());
        eventPublisher.missionStatusChanged(new MissionEvents.MissionStatusChanged(
                m.getId(), companyId, MissionStatus.ASSIGNÉE.name(), MissionStatus.EN_COURS.name(),
                currentUser()));
        return MissionResponse.from(m);
    }

    /** Suspension (chef assigné ou dispatcher). */
    @Transactional
    public MissionResponse suspend(Long id) {
        Long companyId = CompanyContext.require();
        Mission m = findMission(id, companyId);
        if (!MissionStateMachine.canTransition(m.getStatus().name(), "SUSPENDUE")) {
            throw new InvalidTransitionException("Transition impossible : " + m.getStatus() + " → SUSPENDUE");
        }
        if (!AuthContext.isAdminOrDispatcher() && !java.util.Objects.equals(AuthContext.userId(), m.getDriverId())) {
            throw new IllegalStateException("Seul le chauffeur assigné ou le dispatcher peut suspendre");
        }
        String previousStatus = m.getStatus().name();
        transition(m, MissionStatus.SUSPENDUE, "Suspension");
        eventPublisher.missionStatusChanged(new MissionEvents.MissionStatusChanged(
                m.getId(), companyId, previousStatus, MissionStatus.SUSPENDUE.name(), currentUser()));
        return MissionResponse.from(m);
    }

    /** Reprise : SUSPENDUE → EN_COURS (chef assigné ou dispatcher). */
    @Transactional
    public MissionResponse resume(Long id) {
        Long companyId = CompanyContext.require();
        Mission m = findMission(id, companyId);
        if (!MissionStateMachine.canTransition(m.getStatus().name(), "EN_COURS")) {
            throw new InvalidTransitionException("Transition impossible : " + m.getStatus() + " → EN_COURS");
        }
        if (!AuthContext.isAdminOrDispatcher() && !java.util.Objects.equals(AuthContext.userId(), m.getDriverId())) {
            throw new IllegalStateException("Seul le chauffeur assigné ou le dispatcher peut reprendre");
        }
        String previousStatus = m.getStatus().name();
        transition(m, MissionStatus.EN_COURS, "Reprise");
        eventPublisher.missionStatusChanged(new MissionEvents.MissionStatusChanged(
                m.getId(), companyId, previousStatus, MissionStatus.EN_COURS.name(), currentUser()));
        return MissionResponse.from(m);
    }

    /** Achèvement : réservé au chauffeur assigné ; nécessite une preuve de livraison. */
    @Transactional
    public MissionResponse complete(Long id) {
        Long companyId = CompanyContext.require();
        Long user = AuthContext.userId();
        Mission m = findMission(id, companyId);
        if (!MissionStateMachine.canTransition(m.getStatus().name(), "TERMINÉE")) {
            throw new InvalidTransitionException("Transition impossible : " + m.getStatus() + " → TERMINÉE");
        }
        if (!AuthContext.isDriver() || user == null || user.longValue() != m.getDriverId().longValue()) {
            throw new IllegalStateException("Seul le chauffeur assigné peut clôturer la mission");
        }
        Optional<ProofOfDelivery> p = proofRepository.findByMissionId(m.getId());
        if (p.isEmpty()) {
            throw new ConflictException("Préuve de livraison requise pour clôturer la mission");
        }
        String previousStatus = m.getStatus().name();
        transition(m, MissionStatus.TERMINÉE, "Clôture avec preuve de livraison");
        m.setCompletedAt(Instant.now());
        m.setUpdatedAt(Instant.now());
        audit(m, MissionAudit.Action.COMPLETED, null, null, null, currentUser());
        eventPublisher.missionStatusChanged(new MissionEvents.MissionStatusChanged(
                m.getId(), companyId, MissionStatus.EN_COURS.name(), MissionStatus.TERMINÉE.name(),
                currentUser()));
        return MissionResponse.from(m);
    }

    /** Recommandation de routage (demande) : source routing-ai-service, stockée sur la mission. */
    @Transactional
    public MissionResponse requestRoute(Long id) {
        Long companyId = CompanyContext.require();
        AuthContext.requireAdminOrDispatcher();
        Mission m = findMission(id, companyId);
        if (m.getOriginLat() == null || m.getOriginLon() == null
                || m.getDestLat() == null || m.getDestLon() == null) {
            throw new ConflictException("Coordonnées d'origine/destination requises pour le routage");
        }
        // Gabarit du véhicule affecté.
        FleetVehicleDto vehicle = fleetClient.getVehicle(m.getVehicleId(), companyId)
                .orElseThrow(() -> new NotFoundException("Véhicule introuvable : " + m.getVehicleId()));
        FleetProfileDto profile = fleetClient.getProfile(vehicle.profileId(), companyId)
                .orElseThrow(() -> new NotFoundException("Profil camion introuvable pour le véhicule"));
        RoutingClient.RouteRequest req = new RoutingClient.RouteRequest(
                java.util.Map.of("lat", m.getOriginLat(), "lon", m.getOriginLon()),
                java.util.Map.of("lat", m.getDestLat(), "lon", m.getDestLon()),
                java.util.Map.of("height_m", profile.heightCm() / 100.0,
                        "weight_t", profile.maxWeightKg() / 1000.0,
                        "width_m", profile.widthCm() / 100.0,
                        "length_m", profile.lengthCm() / 100.0));
        ma.emsi.smartfleet.mission.client.RoutingCompareResult result =
                routingClient.compare(req);
        if (result.routes() == null || result.routes().isEmpty()) {
            throw new ConflictException("Aucune recommandation de route disponible (routing-ai-service indisponible)");
        }
        var best = result.routes().stream()
                .filter(r -> r.compatible())
                .findFirst()
                .orElseGet(() -> result.routes().get(0));
        m.setRouteId(best.routeId());
        m.setRouteDistanceKm(best.distanceKm());
        m.setRouteDurationMin(best.durationMin());
        m.setRouteJustification(best.justification());
        m.setUpdatedAt(Instant.now());
        audit(m, MissionAudit.Action.ROUTE_UPDATED, "route_id", null,
                best.routeId(), currentUser());
        eventPublisher.missionRouteUpdated(new MissionEvents.MissionRouteUpdated(
                m.getId(), companyId, best.routeId()));
        return MissionResponse.from(m);
    }

    /** Dépôt d'une preuve de livraison (signature, photo, horodatage) ; photo
     *  optionnelle uploadée vers MinIO. */
    @Transactional
    public ProofResponse uploadProof(Long id, ProofRequest req) {
        Long companyId = CompanyContext.require();
        Long user = AuthContext.userId();
        Mission m = findMission(id, companyId);
        if (m.getStatus() == MissionStatus.TERMINÉE) {
            throw new ConflictException("Mission terminée : aucune nouvelle preuve");
        }
        boolean allowed = AuthContext.isAdminOrDispatcher()
                || (AuthContext.isDriver() && user != null
                    && user.longValue() == m.getDriverId().longValue());
        if (!allowed) {
            throw new IllegalStateException("Rôle insuffisant pour déposer une preuve de livraison");
        }
        String photoUrl = null;
        if (req.photoDataBase64() != null && !req.photoDataBase64().isBlank()) {
            byte[] content = Base64.getDecoder().decode(req.photoDataBase64());
            String key = "proofs/" + companyId + "/" + m.getId() + "/photo.jpg";
            minioService.upload(content, key, "image/jpeg");
            photoUrl = minioService.objectUrl(key);
        }
        String signatureData = (req.signatureData() == null || req.signatureData().isBlank())
                ? null : req.signatureData();
        ProofOfDelivery proof = new ProofOfDelivery(m.getId(), req.signatureName(),
                signatureData, photoUrl, req.signedAt(), req.deliveredAt(),
                req.lat(), req.lon());
        ProofOfDelivery saved = proofRepository.save(proof);
        m.setProofUrl(photoUrl);
        m.setUpdatedAt(Instant.now());
        audit(m, MissionAudit.Action.PROOF_UPLOADED, "proof_id", null,
                String.valueOf(saved.getId()), currentUser());
        eventPublisher.missionProofUploaded(new MissionEvents.MissionProofUploaded(
                m.getId(), companyId, saved.getId()));
        return ProofResponse.from(saved);
    }

    // ==== Listes ====
    @Transactional(readOnly = true)
    public List<MissionResponse> list() {
        Long companyId = CompanyContext.require();
        return missionRepository.findByCompanyId(companyId).stream()
                .map(m -> MissionResponse.from(m, stopRepository.findByMissionIdOrderBySeq(m.getId())))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public MissionResponse get(Long id) {
        Long companyId = CompanyContext.require();
        Mission m = findMission(id, companyId);
        return MissionResponse.from(m, stopRepository.findByMissionIdOrderBySeq(m.getId()));
    }

    // ==== Helpers ====
    private void checkCompatibility(Integer cargoWeightKg, FleetProfileDto profile,
                                    CreateMissionRequest req) {
        if (cargoWeightKg != null && cargoWeightKg > profile.payloadKg()) {
            throw new ConflictException("Charge demandée (" + cargoWeightKg + " kg) incompatible "
                    + "avec la capacité du profil camion (" + profile.payloadKg() + " kg)");
        }
        if (req.originLat() != null && req.originLat().isNaN()) {
            throw new ConflictException("Coordonnée d'origine invalide");
        }
    }

    private Mission findMission(Long id, Long companyId) {
        return missionRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new NotFoundException("Mission introuvable : " + id));
    }

    private Shipment findShipment(Long id, Long companyId) {
        return shipmentRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new NotFoundException("Expédition introuvable : " + id));
    }

    private void transition(Mission m, MissionStatus newStatus, String reason) {
        String from = m.getStatus().name();
        if (!MissionStateMachine.canTransition(from, newStatus.name())) {
            throw new InvalidTransitionException("Transition impossible : " + from + " → " + newStatus.name());
        }
        m.setStatus(newStatus);
        m.setUpdatedAt(Instant.now());
        historyRepository.save(new MissionStatusHistory(m.getId(), from,
                newStatus.name(), currentUser(), reason));
    }

    private void audit(Mission m, MissionAudit.Action action, String fieldName,
                       String oldValue, String newValue, String changedBy) {
        auditRepository.save(new MissionAudit(m.getId(), action, fieldName,
                oldValue, newValue, changedBy, MissionAudit.Source.MANUEL));
    }

    private void audit(Shipment s, MissionAudit.Action action, String fieldName,
                       String oldValue, String newValue, String changedBy) {
        auditRepository.save(new MissionAudit(s.getId(), action, fieldName,
                oldValue, newValue, changedBy, MissionAudit.Source.MANUEL));
    }

    private String currentUser() {
        Long id = AuthContext.userId();
        return id == null ? null : String.valueOf(id);
    }
}
