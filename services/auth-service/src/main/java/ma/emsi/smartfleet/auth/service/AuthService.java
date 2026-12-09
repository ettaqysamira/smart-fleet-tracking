package ma.emsi.smartfleet.auth.service;

import ma.emsi.smartfleet.auth.UnauthorizedException;
import ma.emsi.smartfleet.auth.domain.UserAccount;
import ma.emsi.smartfleet.auth.repository.UserAccountRepository;
import ma.emsi.smartfleet.auth.security.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class AuthService {

    private final UserAccountRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserAccountRepository users,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional(readOnly = true)
    public TokenPair login(String email, String password, Long companyId) {
        Optional<UserAccount> found = (companyId != null)
                ? users.findByCompanyIdAndEmail(companyId, email)
                : users.findByEmail(email);

        UserAccount user = found.orElseThrow(() -> new UnauthorizedException("Identifiants invalides"));

        if (!user.isEnabled() || !passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new UnauthorizedException("Identifiants invalides");
        }
        return new TokenPair(
                jwtService.generateAccessToken(user),
                jwtService.generateRefreshToken(user),
                user);
    }

    @Transactional(readOnly = true)
    public TokenPair refresh(String refreshToken) {
        if (!jwtService.isRefreshToken(refreshToken)) {
            throw new UnauthorizedException("Refresh token invalide");
        }
        Long userId = jwtService.getUserId(jwtService.parse(refreshToken));
        UserAccount user = users.findById(userId)
                .orElseThrow(() -> new UnauthorizedException("Compte introuvable"));
        if (!user.isEnabled()) {
            throw new UnauthorizedException("Compte désactivé");
        }
        return new TokenPair(
                jwtService.generateAccessToken(user),
                jwtService.generateRefreshToken(user),
                user);
    }

    /** Paire de jetons accompagnée du compte source. */
    public record TokenPair(String accessToken, String refreshToken, UserAccount user) {
    }
}
