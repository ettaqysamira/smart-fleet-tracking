package ma.emsi.smartfleet.fleet.repository;

import ma.emsi.smartfleet.fleet.domain.Device;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DeviceRepository extends JpaRepository<Device, Long> {

    Optional<Device> findByCompanyIdAndSerial(Long companyId, String serial);

    List<Device> findByCompanyId(Long companyId);
}