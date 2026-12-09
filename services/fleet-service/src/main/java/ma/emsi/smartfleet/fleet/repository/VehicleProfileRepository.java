package ma.emsi.smartfleet.fleet.repository;

import ma.emsi.smartfleet.fleet.domain.VehicleProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VehicleProfileRepository extends JpaRepository<VehicleProfile, Long> {

    Optional<VehicleProfile> findByCompanyIdAndName(Long companyId, String name);

    List<VehicleProfile> findByCompanyId(Long companyId);

    boolean existsByCompanyIdAndName(Long companyId, String name);
}