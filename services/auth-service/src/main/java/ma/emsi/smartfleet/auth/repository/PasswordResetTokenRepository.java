package ma.emsi.smartfleet.auth.repository;

import ma.emsi.smartfleet.auth.domain.PasswordResetToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Accès aux jetons de réinitialisation (stockés hachés). */
public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {

    List<PasswordResetToken> findByUserIdAndUsedFalse(Long userId);

    List<PasswordResetToken> findByTokenHash(String tokenHash);
}