package ma.emsi.smartfleet.fleet.service;

import ma.emsi.smartfleet.fleet.domain.Driver;
import ma.emsi.smartfleet.fleet.domain.DriverLicense;
import ma.emsi.smartfleet.fleet.repository.DriverLicenseRepository;
import ma.emsi.smartfleet.fleet.repository.DriverRepository;
import ma.emsi.smartfleet.fleet.security.CompanyContext;
import ma.emsi.smartfleet.fleet.security.CompanyScoped;
import ma.emsi.smartfleet.fleet.security.AuthContext;
import ma.emsi.smartfleet.fleet.web.dto.DriverRequest;
import ma.emsi.smartfleet.fleet.web.dto.DriverResponse;
import ma.emsi.smartfleet.fleet.web.dto.LicenseRequest;
import ma.emsi.smartfleet.fleet.web.dto.LicenseResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/** Gestion des conducteurs et de leurs permis. */
@Service
@CompanyScoped
public class DriverService {

    private final DriverRepository drivers;
    private final DriverLicenseRepository licenses;

    public DriverService(DriverRepository drivers, DriverLicenseRepository licenses) {
        this.drivers = drivers;
        this.licenses = licenses;
    }

    @Transactional(readOnly = true)
    public List<DriverResponse> list() {
        Long companyId = CompanyContext.require();
        return drivers.findByCompanyId(companyId).stream().map(DriverResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public DriverResponse get(Long id) {
        return DriverResponse.from(scoped(id));
    }

    @Transactional
    public DriverResponse create(DriverRequest req) {
        AuthContext.requireAdminOrDispatcher();
        Long companyId = CompanyContext.require();
        Driver d = new Driver(companyId, req.firstName(), req.lastName(), req.email(),
                req.phone(), req.hireDate());
        return DriverResponse.from(drivers.save(d));
    }

    @Transactional
    public DriverResponse update(Long id, DriverRequest req) {
        AuthContext.requireAdminOrDispatcher();
        Driver d = scoped(id);
        d.setFirstName(req.firstName());
        d.setLastName(req.lastName());
        d.setEmail(req.email());
        d.setPhone(req.phone());
        d.setHireDate(req.hireDate());
        d.setUpdatedAt(Instant.now());
        return DriverResponse.from(d);
    }

    @Transactional(readOnly = true)
    public List<LicenseResponse> licenses(Long driverId) {
        scoped(driverId);
        return licenses.findByDriverId(driverId).stream().map(LicenseResponse::from).toList();
    }

    @Transactional
    public LicenseResponse addLicense(Long driverId, LicenseRequest req) {
        AuthContext.requireAdminOrDispatcher();
        scoped(driverId);
        DriverLicense l = new DriverLicense(driverId, req.category(), req.number(),
                req.issuedAt(), req.expiresAt());
        return LicenseResponse.from(licenses.save(l));
    }

    private Driver scoped(Long id) {
        Long companyId = CompanyContext.require();
        return drivers.findById(id)
                .filter(d -> d.getCompanyId().equals(companyId))
                .orElseThrow(() -> new NotFoundException("Conducteur introuvable"));
    }
}
