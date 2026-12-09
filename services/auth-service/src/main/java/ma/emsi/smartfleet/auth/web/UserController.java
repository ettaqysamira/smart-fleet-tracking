package ma.emsi.smartfleet.auth.web;

import ma.emsi.smartfleet.auth.security.AuthUser;
import ma.emsi.smartfleet.auth.service.UserService;
import ma.emsi.smartfleet.auth.web.dto.UserRequest;
import ma.emsi.smartfleet.auth.web.dto.UserResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/users")
@Validated
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("")
    public ResponseEntity<List<UserResponse>> list(@AuthenticationPrincipal AuthUser principal) {
        return ResponseEntity.ok(userService.list(principal.companyId()));
    }

    @PostMapping("")
    public ResponseEntity<UserResponse> create(@AuthenticationPrincipal AuthUser principal,
                                               @RequestBody @Validated UserRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(userService.create(principal.companyId(), req));
    }

    @GetMapping("/me")
    public ResponseEntity<UserResponse> me(@AuthenticationPrincipal AuthUser principal) {
        return ResponseEntity.ok(userService.get(principal.companyId(), principal.userId()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<UserResponse> get(@AuthenticationPrincipal AuthUser principal,
                                            @PathVariable Long id) {
        return ResponseEntity.ok(userService.get(principal.companyId(), id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<UserResponse> update(@AuthenticationPrincipal AuthUser principal,
                                               @PathVariable Long id,
                                               @RequestBody @Validated UserRequest req) {
        return ResponseEntity.ok(userService.update(principal.companyId(), id, req));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal AuthUser principal,
                                       @PathVariable Long id) {
        userService.delete(principal.companyId(), id);
        return ResponseEntity.noContent().build();
    }
}