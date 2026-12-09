package ma.emsi.smartfleet.fleet.repository;

import ma.emsi.smartfleet.fleet.domain.DriverLicense;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DriverLicenseRepository extends JpaRepository<DriverLicense, Long> {

    List<DriverLicense> findByDriverId(Long driverId);

    Optional<DriverLicense> findByNumber(String number);
}