package ma.emsi.smartfleet.fleet.repository;

import ma.emsi.smartfleet.fleet.domain.Vehicle;
import ma.emsi.smartfleet.fleet.domain.VehicleStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface VehicleRepository extends JpaRepository<Vehicle, Long> {

    Optional<Vehicle> findByCompanyIdAndRegistration(Long companyId, String registration);

    List<Vehicle> findByCompanyIdAndStatus(Long companyId, VehicleStatus status);

    @Query("SELECT v FROM Vehicle v WHERE v.companyId = :companyId AND (LOWER(v.registration) LIKE %:q% OR LOWER(v.brand) LIKE %:q% OR LOWER(v.model) LIKE %:q%)")
    List<Vehicle> searchByCompanyId(Long companyId, String q);

    boolean existsByCompanyIdAndRegistration(Long companyId, String registration);
}