package ma.emsi.smartfleet.mission.repository;

import ma.emsi.smartfleet.mission.domain.Shipment;
import ma.emsi.smartfleet.mission.domain.ShipmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ShipmentRepository extends JpaRepository<Shipment, Long> {

    Optional<Shipment> findByIdAndCompanyId(Long id, Long companyId);

    List<Shipment> findByCompanyId(Long companyId);

    boolean existsByCompanyIdAndReference(Long companyId, String reference);
}
