package ma.emsi.smartfleet.auth.web;

import ma.emsi.smartfleet.auth.service.PasswordResetService;
import ma.emsi.smartfleet.auth.web.dto.ForgotPasswordRequest;
import ma.emsi.smartfleet.auth.web.dto.ResetPasswordRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/** Réinitialisation du mot de passe (routes publiques, exposées via la Gateway). */
@RestController
@RequestMapping("/api/v1/auth")
@Validated
public class PasswordResetController {

    private final PasswordResetService passwordResetService;

    public PasswordResetController(PasswordResetService passwordResetService) {
        this.passwordResetService = passwordResetService;
    }

    /** Demande de réinitialisation : renvoie toujours 200 (pas de révélation de compte). */
    @PostMapping("/forgot-password")
    public ResponseEntity<Void> forgotPassword(@RequestBody @Validated ForgotPasswordRequest req) {
        passwordResetService.createResetToken(req.companyId(), req.email());
        return ResponseEntity.ok().build();
    }

    /** Réinitialisation effective : jeton à usage unique, expirant. */
    @PostMapping("/reset-password")
    public ResponseEntity<Void> resetPassword(@RequestBody @Validated ResetPasswordRequest req) {
        passwordResetService.resetPassword(req.token(), req.newPassword());
        return ResponseEntity.noContent().build();
    }
}