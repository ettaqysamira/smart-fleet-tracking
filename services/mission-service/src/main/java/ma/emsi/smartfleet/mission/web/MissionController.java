package ma.emsi.smartfleet.mission.web;

import jakarta.validation.Valid;
import ma.emsi.smartfleet.mission.security.AuthContext;
import ma.emsi.smartfleet.mission.security.CompanyContext;
import ma.emsi.smartfleet.mission.service.MissionService;
import ma.emsi.smartfleet.mission.service.NotFoundException;
import ma.emsi.smartfleet.mission.web.dto.MissionResponse;
import ma.emsi.smartfleet.mission.web.dto.MissionStatusHistoryResponse;
import ma.emsi.smartfleet.mission.web.dto.ProofRequest;
import ma.emsi.smartfleet.mission.web.dto.ProofResponse;
import ma.emsi.smartfleet.mission.repository.MissionAuditRepository;
import ma.emsi.smartfleet.mission.repository.MissionStatusHistoryRepository;
import ma.emsi.smartfleet.mission.repository.ProofOfDeliveryRepository;
import ma.emsi.smartfleet.mission.web.dto.MissionAuditResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** API des missions (routes /api/v1/missions/** via la Gateway, JWT requis). */
@RestController
@RequestMapping("/api/v1/missions")
public class MissionController {

    private final MissionService missionService;
    private final MissionAuditRepository auditRepository;
    private final MissionStatusHistoryRepository historyRepository;
    private final ProofOfDeliveryRepository proofRepository;

    public MissionController(MissionService missionService,
                             MissionAuditRepository auditRepository,
                             MissionStatusHistoryRepository historyRepository,
                             ProofOfDeliveryRepository proofRepository) {
        this.missionService = missionService;
        this.auditRepository = auditRepository;
        this.historyRepository = historyRepository;
        this.proofRepository = proofRepository;
    }

    @GetMapping
    public List<MissionResponse> list() {
        return missionService.list();
    }

    @GetMapping("/{id}")
    public MissionResponse get(@PathVariable Long id) {
        return missionService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MissionResponse create(@RequestBody MissionService.CreateMissionRequest request) {
        AuthContext.requireAdminOrDispatcher();
        return missionService.createMission(request);
    }

    @PostMapping("/{id}/validate")
    public MissionResponse validate(@PathVariable Long id) {
        return missionService.validate(id);
    }

    @PostMapping("/{id}/start")
    public MissionResponse start(@PathVariable Long id) {
        AuthContext.requireDriver();
        return missionService.start(id);
    }

    @PostMapping("/{id}/suspend")
    public MissionResponse suspend(@PathVariable Long id) {
        return missionService.suspend(id);
    }

    @PostMapping("/{id}/resume")
    public MissionResponse resume(@PathVariable Long id) {
        return missionService.resume(id);
    }

    @PostMapping("/{id}/complete")
    public MissionResponse complete(@PathVariable Long id) {
        AuthContext.requireDriver();
        return missionService.complete(id);
    }

    @PostMapping("/{id}/route")
    public MissionResponse requestRoute(@PathVariable Long id) {
        return missionService.requestRoute(id);
    }

    @PostMapping("/{id}/proof")
    public ProofResponse uploadProof(@PathVariable Long id,
                                     @RequestBody ProofRequest request) {
        return missionService.uploadProof(id, request);
    }

    @GetMapping("/{id}/proof")
    public ProofResponse getProof(@PathVariable Long id) {
        Long companyId = CompanyContext.require();
        missionService.get(id); // vérifie l'isolation entreprise
        return ProofResponse.from(proofRepository.findByMissionId(id)
                .orElseThrow(() -> new NotFoundException("Aucune preuve pour cette mission")));
    }

    @GetMapping("/{id}/history")
    public List<MissionStatusHistoryResponse> history(@PathVariable Long id) {
        missionService.get(id); // vérifie l'isolation entreprise
        return historyRepository.findByMissionIdOrderByChangedAtAsc(id).stream()
                .map(MissionStatusHistoryResponse::from).toList();
    }

    @GetMapping("/{id}/audit")
    public List<MissionAuditResponse> audit(@PathVariable Long id) {
        missionService.get(id); // vérifie l'isolation entreprise
        return auditRepository.findByMissionIdOrderByChangedAtAsc(id).stream()
                .map(MissionAuditResponse::from).toList();
    }
}
