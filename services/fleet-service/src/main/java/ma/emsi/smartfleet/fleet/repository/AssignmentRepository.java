package ma.emsi.smartfleet.fleet.repository;

import ma.emsi.smartfleet.fleet.domain.Assignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface AssignmentRepository extends JpaRepository<Assignment, Long> {

    /** Affectations actives d'un conducteur à un instant donné (pour RG1). */
    @Query("SELECT a FROM Assignment a WHERE a.companyId = :companyId AND a.driverId = :driverId "
            + "AND a.startAt <= :now AND (a.endAt IS NULL OR a.endAt > :now)")
    List<Assignment> findActiveForDriverAt(Long companyId, Long driverId, Instant now);

    /** Affectations d'un conducteur chevauchant une période (RG1). */
    @Query("SELECT a FROM Assignment a WHERE a.companyId = :companyId AND a.driverId = :driverId "
            + "AND a.startAt < :endAnd AND (a.endAt IS NULL OR a.endAt > :startAnd)")
    List<Assignment> findOverlappingForDriver(Long companyId, Long driverId,
                                              Instant startAnd, Instant endAnd);

    /** Affectations chevauchant une période donnée pour un véhicule (RG1 côté véhicule). */
    @Query("SELECT a FROM Assignment a WHERE a.companyId = :companyId AND a.vehicleId = :vehicleId "
            + "AND a.startAt < :endAnd AND (a.endAt IS NULL OR a.endAt > :startAnd)")
    List<Assignment> findOverlappingForVehicle(Long companyId, Long vehicleId,
                                               Instant startAnd, Instant endAnd);

    List<Assignment> findByCompanyIdAndDriverId(Long companyId, Long driverId);

    boolean existsByCompanyIdAndDriverIdAndVehicleId(Long companyId, Long driverId, Long vehicleId);
}