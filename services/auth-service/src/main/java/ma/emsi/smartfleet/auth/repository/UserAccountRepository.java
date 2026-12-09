package ma.emsi.smartfleet.auth.repository;

import ma.emsi.smartfleet.auth.domain.UserAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {

    Optional<UserAccount> findByCompanyIdAndEmail(Long companyId, String email);

    Optional<UserAccount> findByEmail(String email);

    List<UserAccount> findByCompanyIdOrderById(Long companyId);

    boolean existsByCompanyIdAndEmail(Long companyId, String email);
}