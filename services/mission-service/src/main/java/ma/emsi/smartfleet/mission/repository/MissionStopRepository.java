package ma.emsi.smartfleet.mission.repository;

import ma.emsi.smartfleet.mission.domain.MissionStop;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MissionStopRepository extends JpaRepository<MissionStop, Long> {

    List<MissionStop> findByMissionIdOrderBySeq(Long missionId);

    List<MissionStop> findByMissionIdAndTypeOrderBySeq(Long missionId, MissionStop.Type type);
}
