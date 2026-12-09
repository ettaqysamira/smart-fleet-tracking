package ma.emsi.smartfleet.auth.service;

import ma.emsi.smartfleet.auth.UnauthorizedException;
import ma.emsi.smartfleet.auth.domain.PasswordResetToken;
import ma.emsi.smartfleet.auth.domain.UserAccount;
import ma.emsi.smartfleet.auth.repository.PasswordResetTokenRepository;
import ma.emsi.smartfleet.auth.repository.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Test d'intégration Testcontainers (PostgreSQL) du parcours de réinitialisation :
 * jeton valide → nouveau mot de passe actif ; jeton expiré / inconnu → refusé.
 * Non exécuté sans Docker.
 */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {"spring.flyway.enabled=true"})
class PasswordResetIT {

    @Container
    static PostgreSQLContainer<?> pg = new PostgreSQLContainer<>("postgres:16");

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", pg::getJdbcUrl);
        r.add("spring.datasource.username", pg::getUsername);
        r.add("spring.datasource.password", pg::getPassword);
    }

    @Autowired
    private PasswordResetService resetService;

    @Autowired
    private AuthService authService;

    @Autowired
    private UserAccountRepository users;

    @Autowired
    private PasswordResetTokenRepository tokens;

    private UserAccount user(String email) {
        return users.findByEmail(email).orElseThrow();
    }

    @Test
    void jetonValideReinitialiseLeMotDePasse() {
        String raw = resetService.createResetToken(1L, "admin@acme.ma").orElseThrow();

        resetService.resetPassword(raw, "nouveau_mot_de_passe");

        assertThat(authService.login("admin@acme.ma", "nouveau_mot_de_passe", null).accessToken()).isNotBlank();
        assertThatThrownBy(() -> authService.login("admin@acme.ma", "password", null))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void jetonExpireEstRefuse() {
        UserAccount driver = user("driver1@acme.ma");
        tokens.save(new PasswordResetToken(driver.getId(), sha256Hex("jeton-expire"), Instant.now().minusSeconds(60)));

        assertThatThrownBy(() -> resetService.resetPassword("jeton-expire", "motdepasse123"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void jetonInconnuEstRefuse() {
        assertThatThrownBy(() -> resetService.resetPassword("jeton-inconnu", "motdepasse123"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void jetonUsageUniqueApresReinitialisation() {
        String raw = resetService.createResetToken(1L, "driver2@acme.ma").orElseThrow();
        resetService.resetPassword(raw, "premier_nouveau_mdp");

        // Le même jeton ne peut pas resservir.
        assertThatThrownBy(() -> resetService.resetPassword(raw, "deuxieme_nouveau_mdp"))
                .isInstanceOf(IllegalArgumentException.class);
        // Le mot de passe reste celui du premier reset.
        assertThat(authService.login("driver2@acme.ma", "premier_nouveau_mdp", null).accessToken()).isNotBlank();
    }

    private static String sha256Hex(String raw) {
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}