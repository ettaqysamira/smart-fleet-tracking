package ma.emsi.smartfleet.fleet.service;

import ma.emsi.smartfleet.fleet.domain.Device;
import ma.emsi.smartfleet.fleet.domain.DeviceKind;
import ma.emsi.smartfleet.fleet.repository.DeviceRepository;
import ma.emsi.smartfleet.fleet.security.CompanyContext;
import ma.emsi.smartfleet.fleet.security.CompanyScoped;
import ma.emsi.smartfleet.fleet.security.AuthContext;
import ma.emsi.smartfleet.fleet.web.dto.DeviceRequest;
import ma.emsi.smartfleet.fleet.web.dto.DeviceResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Gestion des dispositifs GPS / simulateurs. */
@Service
@CompanyScoped
public class DeviceService {

    private final DeviceRepository devices;

    public DeviceService(DeviceRepository devices) {
        this.devices = devices;
    }

    @Transactional(readOnly = true)
    public List<DeviceResponse> list() {
        Long companyId = CompanyContext.require();
        return devices.findByCompanyId(companyId).stream().map(DeviceResponse::from).toList();
    }

    @Transactional
    public DeviceResponse create(DeviceRequest req) {
        AuthContext.requireAdminOrDispatcher();
        Long companyId = CompanyContext.require();
        Device d = new Device(companyId, req.label(),
                DeviceKind.valueOf(req.kind()), req.serial(), req.vehicleId());
        return DeviceResponse.from(devices.save(d));
    }

    @Transactional
    public DeviceResponse attach(Long id, Long vehicleId) {
        AuthContext.requireAdminOrDispatcher();
        Device d = scoped(id);
        d.setVehicleId(vehicleId);
        return DeviceResponse.from(d);
    }

    private Device scoped(Long id) {
        Long companyId = CompanyContext.require();
        return devices.findById(id)
                .filter(d -> d.getCompanyId().equals(companyId))
                .orElseThrow(() -> new NotFoundException("Dispositif introuvable"));
    }
}
