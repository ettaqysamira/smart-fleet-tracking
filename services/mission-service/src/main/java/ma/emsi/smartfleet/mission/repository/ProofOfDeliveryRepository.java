package ma.emsi.smartfleet.mission.repository;

import ma.emsi.smartfleet.mission.domain.ProofOfDelivery;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ProofOfDeliveryRepository extends JpaRepository<ProofOfDelivery, Long> {

    Optional<ProofOfDelivery> findByMissionId(Long missionId);
}
