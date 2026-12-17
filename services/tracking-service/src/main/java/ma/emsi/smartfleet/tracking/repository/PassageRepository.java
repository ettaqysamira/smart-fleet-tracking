package ma.emsi.smartfleet.tracking.repository;

import ma.emsi.smartfleet.tracking.domain.Passage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/** Accès aux passages (Trajet ↔ Point avec heure de passage). */
@Repository
public interface PassageRepository extends JpaRepository<Passage, Long> {

    List<Passage> findByCompanyIdAndTripIdOrderByPassedAtAsc(Long companyId, Long tripId);

    Optional<Passage> findTopByTripIdOrderByPassedAtDesc(Long tripId);
}
