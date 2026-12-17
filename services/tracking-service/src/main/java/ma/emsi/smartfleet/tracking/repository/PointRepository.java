package ma.emsi.smartfleet.tracking.repository;

import ma.emsi.smartfleet.tracking.domain.Point;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/** Accès aux points géographiques nommés. */
@Repository
public interface PointRepository extends JpaRepository<Point, Long> {

    List<Point> findByCompanyIdOrderByNameAsc(Long companyId);

    boolean existsByCompanyIdAndNameIgnoreCase(Long companyId, String name);
}
