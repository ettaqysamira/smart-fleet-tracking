package ma.emsi.smartfleet.fleet.repository;

import ma.emsi.smartfleet.fleet.domain.Driver;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DriverRepository extends JpaRepository<Driver, Long> {

    Optional<Driver> findByCompanyIdAndEmail(Long companyId, String email);

    List<Driver> findByCompanyId(Long companyId);
}