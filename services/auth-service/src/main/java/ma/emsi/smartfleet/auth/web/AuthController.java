package ma.emsi.smartfleet.auth.web;

import ma.emsi.smartfleet.auth.domain.Role;
import ma.emsi.smartfleet.auth.security.AuthUser;
import ma.emsi.smartfleet.auth.security.JwtService;
import ma.emsi.smartfleet.auth.service.AuthService;
import ma.emsi.smartfleet.auth.web.dto.LoginRequest;
import ma.emsi.smartfleet.auth.web.dto.RefreshRequest;
import ma.emsi.smartfleet.auth.web.dto.TokenResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
@Validated
public class AuthController {

    private final AuthService authService;
    private final JwtService jwtService;

    public AuthController(AuthService authService, JwtService jwtService) {
        this.authService = authService;
        this.jwtService = jwtService;
    }

    @PostMapping("/login")
    public ResponseEntity<TokenResponse> login(@RequestBody @Validated LoginRequest req) {
        AuthService.TokenPair pair = authService.login(req.email(), req.password(), req.companyId());
        return ResponseEntity.ok(buildTokenResponse(pair));
    }

    @PostMapping("/refresh")
    public ResponseEntity<TokenResponse> refresh(@RequestBody @Validated RefreshRequest req) {
        AuthService.TokenPair pair = authService.refresh(req.refreshToken());
        return ResponseEntity.ok(buildTokenResponse(pair));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout() {
        // Sans état côté serveur : le client supprime ses tokens.
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public ResponseEntity<Role> me(@AuthenticationPrincipal AuthUser principal) {
        return ResponseEntity.ok(principal.role());
    }

    private TokenResponse buildTokenResponse(AuthService.TokenPair pair) {
        long expiresIn = pair.accessToken().length() > 0 ? 900_000 : 0;
        return new TokenResponse(
                pair.accessToken(), pair.refreshToken(), "Bearer",
                pair.user().getRole(), pair.user().getCompanyId(), expiresIn);
    }
}