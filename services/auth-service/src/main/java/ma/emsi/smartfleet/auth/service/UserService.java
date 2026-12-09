package ma.emsi.smartfleet.auth.service;

import ma.emsi.smartfleet.auth.domain.Role;
import ma.emsi.smartfleet.auth.domain.UserAccount;
import ma.emsi.smartfleet.auth.repository.UserAccountRepository;
import ma.emsi.smartfleet.auth.web.dto.UserRequest;
import ma.emsi.smartfleet.auth.web.dto.UserResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Gestion des comptes, cloisonnée par entreprise. */
@Service
public class UserService {

    private final UserAccountRepository users;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserAccountRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<UserResponse> list(Long companyId) {
        return users.findByCompanyIdOrderById(companyId).stream().map(UserResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public UserResponse get(Long companyId, Long id) {
        return UserResponse.from(scoped(companyId, id));
    }

    @Transactional
    public UserResponse create(Long companyId, UserRequest req) {
        if (users.existsByCompanyIdAndEmail(companyId, req.email())) {
            throw new IllegalArgumentException("Email déjà utilisé dans l'entreprise");
        }
        Role role = Role.valueOf(req.role());
        UserAccount user = new UserAccount(
                companyId, req.email(), passwordEncoder.encode(req.password()),
                req.firstName(), req.lastName(), role);
        return UserResponse.from(users.save(user));
    }

    @Transactional
    public UserResponse update(Long companyId, Long id, UserRequest req) {
        UserAccount user = scoped(companyId, id);
        if (!user.getEmail().equals(req.email())
                && users.existsByCompanyIdAndEmail(companyId, req.email())) {
            throw new IllegalArgumentException("Email déjà utilisé dans l'entreprise");
        }
        user.setFirstName(req.firstName());
        user.setLastName(req.lastName());
        user.setRole(Role.valueOf(req.role()));
        if (req.password() != null && !req.password().isBlank()) {
            user.setPasswordHash(passwordEncoder.encode(req.password()));
        }
        user.touch();
        return UserResponse.from(user);
    }

    @Transactional
    public void delete(Long companyId, Long id) {
        users.delete(scoped(companyId, id));
    }

    private UserAccount scoped(Long companyId, Long id) {
        return users.findById(id)
                .filter(u -> u.getCompanyId().equals(companyId))
                .orElseThrow(() -> new IllegalArgumentException("Utilisateur introuvable"));
    }
}