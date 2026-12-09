package ma.emsi.smartfleet.tracking.repository;

import ma.emsi.smartfleet.tracking.domain.Zone;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/** Accès aux zones de geofencing. */
@Repository
public interface ZoneRepository extends JpaRepository<Zone, Long> {

    List<Zone> findByCompanyId(Long companyId);
}