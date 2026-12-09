package ma.emsi.smartfleet.auth.service;

import ma.emsi.smartfleet.auth.domain.Role;
import ma.emsi.smartfleet.auth.domain.UserAccount;
import ma.emsi.smartfleet.auth.security.JwtService;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/** Tests unitaires du service JWT (pas de base de données requise). */
class JwtServiceTest {

    private static final String SECRET = "dev_jwt_secret_min_256_bits_a_changer";

    private static UserAccount user() {
        return new UserAccount(1L, 42L, "driver@example.com", "Jane", "Doe", Role.DRIVER);
    }

    private JwtService jwt() {
        return new JwtService(SECRET, Duration.ofMinutes(15).toMillis(),
                Duration.ofDays(7).toMillis());
    }

    @Test
    void accessTokenCarryCompanyIdAndRole() {
        var claims = jwt().parse(jwt().generateAccessToken(user()));
        assertThat(jwtServiceId(claims)).isEqualTo(1L);
        assertThat(jwt().getCompanyId(claims)).isEqualTo(42L);
        assertThat(jwt().getRole(claims)).isEqualTo(Role.DRIVER);
        assertThat(claims.get("type", String.class)).isEqualTo("access");
    }

    @Test
    void refreshTokenIsMarked() {
        var claims = jwt().parse(jwt().generateRefreshToken(user()));
        assertThat(jwt().isRefreshToken(jwt().generateRefreshToken(user()))).isTrue();
        assertThat(claims.get("type", String.class)).isEqualTo("refresh");
        assertThat(jwt().getUserId(claims)).isEqualTo(1L);
    }

    // jjwt Claims.getSubject returns String.
    private Long jwtServiceId(io.jsonwebtoken.Claims claims) {
        return Long.valueOf(claims.getSubject());
    }
}