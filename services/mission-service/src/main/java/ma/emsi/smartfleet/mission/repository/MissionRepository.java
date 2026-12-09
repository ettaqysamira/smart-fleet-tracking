package ma.emsi.smartfleet.mission.repository;

import ma.emsi.smartfleet.mission.domain.Mission;
import ma.emsi.smartfleet.mission.domain.MissionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface MissionRepository extends JpaRepository<Mission, Long> {

    Optional<Mission> findByIdAndCompanyId(Long id, Long companyId);

    List<Mission> findByCompanyId(Long companyId);

    List<Mission> findByCompanyIdAndDriverId(Long companyId, Long driverId);

    List<Mission> findByCompanyIdAndVehicleId(Long companyId, Long vehicleId);

    List<Mission> findByCompanyIdAndStatus(Long companyId, MissionStatus status);

    @Query("SELECT m FROM Mission m WHERE m.companyId = :companyId AND " +
           "m.startedAt IS NOT NULL AND m.completedAt IS NULL AND m.status = 'EN_COURS'")
    List<Mission> findActiveByCompanyId(Long companyId);

    boolean existsByCompanyIdAndReference(Long companyId, String reference);
}
