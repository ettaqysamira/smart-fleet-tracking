package ma.emsi.smartfleet.mission.repository;

import ma.emsi.smartfleet.mission.domain.MissionAudit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MissionAuditRepository extends JpaRepository<MissionAudit, Long> {

    List<MissionAudit> findByMissionIdOrderByChangedAtAsc(Long missionId);
}
