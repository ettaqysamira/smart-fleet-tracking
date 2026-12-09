package ma.emsi.smartfleet.auth.service;

import ma.emsi.smartfleet.auth.domain.PasswordResetToken;
import ma.emsi.smartfleet.auth.domain.UserAccount;
import ma.emsi.smartfleet.auth.repository.PasswordResetTokenRepository;
import ma.emsi.smartfleet.auth.repository.UserAccountRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

/**
 * Réinitialisation du mot de passe par jeton à usage unique, expirant, stocké haché.
 * Le jeton brut (32 octets aléatoires) n'est jamais stocké : seul son SHA-256 l'est.
 */
@Service
public class PasswordResetService {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserAccountRepository users;
    private final PasswordResetTokenRepository tokens;
    private final PasswordEncoder passwordEncoder;
    private final long ttlMs;

    public PasswordResetService(UserAccountRepository users,
                                PasswordResetTokenRepository tokens,
                                PasswordEncoder passwordEncoder,
                                @Value("${auth.reset-token-ttl-ms:1800000}") long ttlMs) {
        this.users = users;
        this.tokens = tokens;
        this.passwordEncoder = passwordEncoder;
        this.ttlMs = ttlMs;
    }

    /**
     * Crée un jeton de réinitialisation pour le couple (entreprise, email).
     * Renvoie le jeton brut (à envoyer par e-mail) ou vide si le compte n'existe pas
     * (pas de révélation d'existence de compte).
     */
    @Transactional
    public Optional<String> createResetToken(Long companyId, String email) {
        Optional<UserAccount> found = users.findByCompanyIdAndEmail(companyId, email);
        if (found.isEmpty()) {
            log.info("Demande de réinitialisation pour un compte inconnu (companyId={}, email={}) — aucun jeton émis",
                    companyId, email);
            return Optional.empty();
        }
        UserAccount user = found.get();
        if (!user.isEnabled()) {
            return Optional.empty();
        }
        // Invalide les jetons en cours de ce compte.
        List<PasswordResetToken> pending = tokens.findByUserIdAndUsedFalse(user.getId());
        pending.forEach(t -> t.setUsed(true));
        tokens.saveAll(pending);

        String raw = generateRawToken();
        tokens.save(new PasswordResetToken(user.getId(), sha256Hex(raw), Instant.now().plusMillis(ttlMs)));
        // Simulation d'envoi d'e-mail : le jeton brut est journalisé (à remplacer par un mailer en production).
        log.info("Jeton de réinitialisation (démo, %s) pour %s : %s", ttlMs / 60000 + " min", email, raw);
        return Optional.of(raw);
    }

    /**
     * Réinitialise le mot de passe à partir d'un jeton brut.
     * Le jeton doit exister, ne pas avoir été utilisé et ne pas être expiré (usage unique).
     */
    @Transactional
    public void resetPassword(String rawToken, String newPassword) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new IllegalArgumentException("Jeton de réinitialisation invalide");
        }
        String hash = sha256Hex(rawToken);
        List<PasswordResetToken> candidates = tokens.findByTokenHash(hash);
        Instant now = Instant.now();
        PasswordResetToken valid = candidates.stream()
                .filter(t -> !t.isUsed())
                .filter(t -> t.getExpiresAt().isAfter(now))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Jeton de réinitialisation invalide ou expiré"));

        UserAccount user = users.findById(valid.getUserId())
                .orElseThrow(() -> new IllegalArgumentException("Compte introuvable"));
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.touch();
        users.save(user);

        valid.setUsed(true);
        tokens.save(valid);
        // Un seul jeton par réinitialisation : les autres jetons en cours sont invalidés.
        tokens.findByUserIdAndUsedFalse(user.getId()).forEach(t -> {
            t.setUsed(true);
            tokens.save(t);
        });
    }

    private static String generateRawToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    private static String sha256Hex(String raw) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 indisponible", e);
        }
    }
}