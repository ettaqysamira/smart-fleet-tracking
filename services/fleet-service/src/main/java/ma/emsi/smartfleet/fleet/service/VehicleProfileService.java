package ma.emsi.smartfleet.fleet.service;

import ma.emsi.smartfleet.fleet.domain.VehicleProfile;
import ma.emsi.smartfleet.fleet.repository.VehicleProfileRepository;
import ma.emsi.smartfleet.fleet.security.CompanyContext;
import ma.emsi.smartfleet.fleet.security.CompanyScoped;
import ma.emsi.smartfleet.fleet.security.AuthContext;
import ma.emsi.smartfleet.fleet.web.dto.VehicleProfileRequest;
import ma.emsi.smartfleet.fleet.web.dto.VehicleProfileResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/** Gestion des profils camion (poids, gabarit, consommation). */
@Service
@CompanyScoped
public class VehicleProfileService {

    private final VehicleProfileRepository profiles;

    public VehicleProfileService(VehicleProfileRepository profiles) {
        this.profiles = profiles;
    }

    @Transactional(readOnly = true)
    public List<VehicleProfileResponse> list() {
        Long companyId = CompanyContext.require();
        return profiles.findByCompanyId(companyId).stream().map(VehicleProfileResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public VehicleProfileResponse get(Long id) {
        return VehicleProfileResponse.from(scoped(id));
    }

    @Transactional
    public VehicleProfileResponse create(VehicleProfileRequest req) {
        AuthContext.requireAdminOrDispatcher();
        Long companyId = CompanyContext.require();
        if (profiles.existsByCompanyIdAndName(companyId, req.name())) {
            throw new ConflictException("Nom de profil déjà utilisé");
        }
        VehicleProfile p = new VehicleProfile(companyId, req.name(), req.maxWeightKg(),
                req.heightCm(), req.widthCm(), req.lengthCm(), req.payloadKg(),
                BigDecimal.valueOf(req.consumptionLPer100Km()));
        return VehicleProfileResponse.from(profiles.save(p));
    }

    @Transactional
    public VehicleProfileResponse update(Long id, VehicleProfileRequest req) {
        AuthContext.requireAdminOrDispatcher();
        VehicleProfile p = scoped(id);
        p.setName(req.name());
        p.setMaxWeightKg(req.maxWeightKg());
        p.setHeightCm(req.heightCm());
        p.setWidthCm(req.widthCm());
        p.setLengthCm(req.lengthCm());
        p.setPayloadKg(req.payloadKg());
        p.setConsumptionLPer100Km(BigDecimal.valueOf(req.consumptionLPer100Km()));
        return VehicleProfileResponse.from(p);
    }

    private VehicleProfile scoped(Long id) {
        Long companyId = CompanyContext.require();
        return profiles.findById(id)
                .filter(p -> p.getCompanyId().equals(companyId))
                .orElseThrow(() -> new NotFoundException("Profil introuvable"));
    }
}
