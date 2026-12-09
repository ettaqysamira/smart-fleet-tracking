package ma.emsi.smartfleet.auth.service;

import ma.emsi.smartfleet.auth.UnauthorizedException;
import ma.emsi.smartfleet.auth.domain.Role;
import ma.emsi.smartfleet.auth.domain.UserAccount;
import ma.emsi.smartfleet.auth.repository.UserAccountRepository;
import ma.emsi.smartfleet.auth.security.JwtService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

/** Tests unitaires du service d'authentification (repository mocke). */
class AuthServiceTest {

    private static final String SECRET = "dev_jwt_secret_min_256_bits_a_changer";

    private static final String PASSWORD_HASH = "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";

    private UserAccount repoUser() {
        return new UserAccount(42L, "driver@example.com", PASSWORD_HASH, "Jane", "Doe", Role.DRIVER);
    }

    private AuthService service(boolean passwordMatches) {
        UserAccountRepository repo = mock(UserAccountRepository.class);
        when(repo.findByEmail("driver@example.com")).thenReturn(Optional.of(repoUser()));
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        when(encoder.matches(ArgumentMatchers.anyString(), ArgumentMatchers.eq(PASSWORD_HASH)))
                .thenReturn(passwordMatches);
        return new AuthService(repo, encoder, new JwtService(SECRET, 900_000L, 604_800_000L));
    }

    @Test
    void loginOk() {
        var pair = service(true).login("driver@example.com", "password", null);
        assertThat(pair.accessToken()).isNotBlank();
        assertThat(pair.refreshToken()).isNotBlank();
        assertThat(pair.user().getRole()).isEqualTo(Role.DRIVER);
        assertThat(pair.user().getCompanyId()).isEqualTo(42L);
    }

    @Test
    void badPasswordRejected() {
        assertThatThrownBy(() -> service(false).login("driver@example.com", "wrong", null))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void unknownUserRejected() {
        UserAccountRepository repo = mock(UserAccountRepository.class);
        when(repo.findByEmail("inconnu@example.com")).thenReturn(Optional.empty());
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        when(encoder.matches(ArgumentMatchers.anyString(), ArgumentMatchers.anyString()))
                .thenReturn(false);
        assertThatThrownBy(() -> new AuthService(repo, encoder,
                new JwtService(SECRET, 900_000L, 604_800_000L))
                .login("inconnu@example.com", "password", null))
                .isInstanceOf(UnauthorizedException.class);
    }
}