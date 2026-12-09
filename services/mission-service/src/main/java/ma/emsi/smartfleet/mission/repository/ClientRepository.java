package ma.emsi.smartfleet.mission.repository;

import ma.emsi.smartfleet.mission.domain.Client;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ClientRepository extends JpaRepository<Client, Long> {

    Optional<Client> findByIdAndCompanyId(Long id, Long companyId);

    List<Client> findByCompanyId(Long companyId);
}
