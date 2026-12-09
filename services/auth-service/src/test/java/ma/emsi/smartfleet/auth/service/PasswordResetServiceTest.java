package ma.emsi.smartfleet.auth.service;

import ma.emsi.smartfleet.auth.domain.PasswordResetToken;
import ma.emsi.smartfleet.auth.domain.Role;
import ma.emsi.smartfleet.auth.domain.UserAccount;
import ma.emsi.smartfleet.auth.repository.PasswordResetTokenRepository;
import ma.emsi.smartfleet.auth.repository.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/** Tests unitaires du service de réinitialisation (repository mocke). */
class PasswordResetServiceTest {

    private static final String PASSWORD_HASH = "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";

    private final UserAccountRepository users = mock(UserAccountRepository.class);
    private final PasswordResetTokenRepository tokens = mock(PasswordResetTokenRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);

    private PasswordResetService service() {
        return new PasswordResetService(users, tokens, encoder, 1_800_000L);
    }

    private UserAccount user() {
        return new UserAccount(1L, "admin@acme.ma", PASSWORD_HASH, "Amine", "Admin", Role.ADMIN);
    }

    @Test
    void createTokenStockeHacheEtNonLeJetonBrut() {
        when(users.findByCompanyIdAndEmail(1L, "admin@acme.ma")).thenReturn(Optional.of(user()));
        when(tokens.findByUserIdAndUsedFalse(any())).thenReturn(List.of());
        when(tokens.save(any(PasswordResetToken.class))).thenAnswer(i -> i.getArgument(0));

        Optional<String> raw = service().createResetToken(1L, "admin@acme.ma");

        assertThat(raw).isPresent();
        ArgumentCaptor<PasswordResetToken> captor = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(tokens).save(captor.capture());
        PasswordResetToken saved = captor.getValue();
        assertThat(saved.getTokenHash()).isNotEqualTo(raw.get());       // stocké haché
        assertThat(saved.getTokenHash()).hasSize(64);                   // SHA-256 hex
        assertThat(saved.isUsed()).isFalse();
        assertThat(saved.getExpiresAt()).isAfter(Instant.now());
    }

    @Test
    void createTokenCompteInconnuNeRienEmettre() {
        when(users.findByCompanyIdAndEmail(2L, "inconnu@globex.ma")).thenReturn(Optional.empty());

        assertThat(service().createResetToken(2L, "inconnu@globex.ma")).isEmpty();
        verify(tokens, never()).save(any());
    }

    @Test
    void resetAvecJetonValideChangeLeMotDePasse() {
        UserAccount u = user();
        when(users.findByCompanyIdAndEmail(1L, "admin@acme.ma")).thenReturn(Optional.of(u));
        when(tokens.findByUserIdAndUsedFalse(any())).thenReturn(List.of());
        when(tokens.save(any(PasswordResetToken.class))).thenAnswer(i -> i.getArgument(0));
        String raw = service().createResetToken(1L, "admin@acme.ma").orElseThrow();

        // Le jeton est retrouvé par son hash stocké.
        PasswordResetToken stored = new PasswordResetToken(u.getId(), sha256Hex(raw), Instant.now().plusSeconds(600));
        when(tokens.findByTokenHash(sha256Hex(raw))).thenReturn(List.of(stored));
        when(users.findById(u.getId())).thenReturn(Optional.of(u));
        when(encoder.encode("nouveau_mot_de_passe")).thenReturn("nouveau_hash");

        service().resetPassword(raw, "nouveau_mot_de_passe");

        assertThat(u.getPasswordHash()).isEqualTo("nouveau_hash");
        assertThat(stored.isUsed()).isTrue();   // usage unique
        verify(users).save(u);
    }

    @Test
    void resetAvecJetonInconnuRefuse() {
        when(tokens.findByTokenHash(anyString())).thenReturn(List.of());

        assertThatThrownBy(() -> service().resetPassword("jeton-inconnu", "motdepasse123"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void resetAvecJetonExpireRefuse() {
        PasswordResetToken expired = new PasswordResetToken(1L, "hash", Instant.now().minusSeconds(60));
        when(tokens.findByTokenHash("hash")).thenReturn(List.of(expired));

        assertThatThrownBy(() -> service().resetPassword("jeton-expire", "motdepasse123"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void resetAvecJetonDejaUtiliseRefuse() {
        PasswordResetToken used = new PasswordResetToken(1L, "hash", Instant.now().plusSeconds(600));
        used.setUsed(true);
        when(tokens.findByTokenHash("hash")).thenReturn(List.of(used));

        assertThatThrownBy(() -> service().resetPassword("jeton-deja-utilise", "motdepasse123"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static String sha256Hex(String raw) {
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            return java.util.HexFormat.of().formatHex(digest.digest(raw.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}