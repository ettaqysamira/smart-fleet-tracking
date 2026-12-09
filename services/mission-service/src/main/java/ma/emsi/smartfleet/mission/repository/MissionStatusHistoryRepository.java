package ma.emsi.smartfleet.mission.repository;

import ma.emsi.smartfleet.mission.domain.MissionStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MissionStatusHistoryRepository extends JpaRepository<MissionStatusHistory, Long> {

    List<MissionStatusHistory> findByMissionIdOrderByChangedAtAsc(Long missionId);
}
