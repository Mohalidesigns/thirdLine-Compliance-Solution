package com.atheris.compliance.tenant.backend.modules.users.service;

import com.atheris.compliance.tenant.backend.modules.auth.entity.InviteToken;
import com.atheris.compliance.tenant.backend.modules.auth.repository.*;
import com.atheris.compliance.tenant.backend.modules.ldap.service.LdapAuthService;
import com.atheris.compliance.tenant.backend.modules.users.dto.*;
import com.atheris.compliance.tenant.backend.modules.users.entity.User;
import com.atheris.compliance.tenant.backend.modules.users.repository.UserRepository;
import com.atheris.compliance.tenant.backend.shared.exception.ApiException;
import com.atheris.compliance.tenant.backend.shared.util.AppRole;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class UserService {

    private final UserRepository users;
    private final InviteTokenRepository inviteTokens;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwordEncoder;
    private final LdapAuthService ldapAuth;
    private final ScreenAccessService screenAccessService;
    private final com.atheris.compliance.tenant.backend.shared.email.EmailService emailService;
    private final com.atheris.compliance.tenant.backend.modules.org.repository.OwnerRepository owners;
    private final com.atheris.compliance.tenant.backend.modules.users.repository.RoleRepository roles;

    public List<UserDto> findAll() {
        return findAll(null, false);
    }

    public List<UserDto> findAll(String q) {
        return findAll(q, false);
    }

    /**
     * Users, optionally narrowed to those whose name, email or job title contains {@code q}.
     * Settings asks for inactive users too (deactivated, pending invites) so they can be reactivated.
     */
    public List<UserDto> findAll(String q, boolean includeInactive) {
        List<User> pool = includeInactive ? users.findAll() : users.findByIsActiveTrue();
        String needle = q == null ? "" : q.trim().toLowerCase();
        return pool.stream()
            .filter(u -> needle.isEmpty() || contains(u.getEmail(), needle)
                || contains(u.getFullName(), needle) || contains(u.getJobTitle(), needle))
            .sorted(java.util.Comparator.comparing((User u) -> !Boolean.TRUE.equals(u.getIsActive()))
                .thenComparing(u -> u.getFullName() == null ? "" : u.getFullName(), String.CASE_INSENSITIVE_ORDER))
            .map(this::toDto)
            .toList();
    }

    private static boolean contains(String value, String needle) {
        return value != null && value.toLowerCase().contains(needle);
    }

    public UserDto findById(Integer id) {
        return toDto(users.findById(id)
            .orElseThrow(() -> ApiException.notFound("User not found: " + id)), true);
    }

    @Transactional
    public UserDto invite(InviteUserRequest req, Integer invitedBy) {
        if (users.existsByEmail(req.getEmail().toLowerCase()))
            throw ApiException.conflict("already_exists", "A user with this email already exists");
        if (req.getRole() == null || roles.findByCodeAndIsActiveTrue(req.getRole()).isEmpty())
            throw ApiException.badRequest("Invalid role: " + req.getRole());

        User user = User.builder()
            .email(req.getEmail().toLowerCase().trim()).fullName(req.getFullName())
            .jobTitle(req.getJobTitle()).department(req.getDepartment()).role(req.getRole())
            .scope(screenAccessService.defaultScopeForRole(req.getRole()).name())
            .inviteStatus("pending").invitedByUserId(invitedBy).invitedAt(Instant.now())
            .isActive(true).build();
        users.save(user);
        placeStakeholder(user, req);
        String raw = generateToken();
        inviteTokens.save(InviteToken.builder()
            .userId(user.getUserId()).token(raw).tokenHash(sha256(raw))
            .tokenType("invite")
            .expiresAt(Instant.now().plus(72, ChronoUnit.HOURS))
            .createdByUserId(invitedBy).build());
        sendInviteEmail(user, raw);
        log.info("Invite sent to {} (role: {})", user.getEmail(), user.getRole());
        return toDto(user, true);
    }

    private void placeStakeholder(User user, InviteUserRequest req) {
        com.atheris.compliance.tenant.backend.modules.org.entity.Owner existing =
            owners.findFirstByEmailIgnoreCase(user.getEmail()).orElse(null);
        if (existing != null) {
            if (existing.getUserId() == null) existing.setUserId(user.getUserId());
            if (req.getDepartmentId() != null) existing.setDepartmentId(req.getDepartmentId());
            if (req.getTeamId() != null) existing.setTeamId(req.getTeamId());
            owners.save(existing);
            return;
        }
        if (req.getDepartmentId() != null) {
            owners.save(com.atheris.compliance.tenant.backend.modules.org.entity.Owner.builder()
                .fullName(user.getFullName()).email(user.getEmail())
                .departmentId(req.getDepartmentId()).teamId(req.getTeamId())
                .userId(user.getUserId()).isActive(true).build());
        }
    }

    private void sendInviteEmail(User user, String token) {
        String link = emailService.baseUrl() + "/accept-invite/" + token;
        String body = "Hello " + user.getFullName() + ",\n\n"
            + "You have been invited to your organisation's Verity compliance workspace.\n\n"
            + "Role: " + user.getRole() + "\n"
            + "This invite link expires in 72 hours.";
        emailService.send(user.getEmail(), "You're invited to Verity Compliance", body, link);
    }

    @Transactional
    public void changePassword(Integer userId, ChangePasswordRequest req) {
        User user = users.findById(userId)
            .orElseThrow(() -> ApiException.notFound("User not found: " + userId));
        // 400, not 401: the session is valid, only the submitted field is wrong, and a
        // 401 would make the client refresh its token and replay the request.
        if (!passwordEncoder.matches(req.getCurrentPassword(), user.getPasswordHash()))
            throw ApiException.badRequest("current_password_incorrect", "Current password incorrect");
        if (req.getNewPassword() == null || !req.getNewPassword().equals(req.getConfirmPassword()))
            throw ApiException.badRequest("password_mismatch", "Passwords do not match");
        user.setPasswordHash(passwordEncoder.encode(req.getNewPassword()));
        user.setPasswordChangedAt(Instant.now());
        users.save(user);
        refreshTokens.findByUserIdAndIsRevokedFalse(userId).forEach(rt -> {
            rt.setIsRevoked(true);
            rt.setRevokedAt(Instant.now());
            rt.setRevokedReason("password_change");
            refreshTokens.save(rt);
        });
    }

    @Transactional
    public void deactivate(Integer userId, Integer actorUserId) {
        User user = users.findById(userId)
            .orElseThrow(() -> ApiException.notFound("User not found: " + userId));
        if (userId.equals(actorUserId))
            throw ApiException.conflict("cannot_deactivate_self", "You cannot deactivate your own account");
        if (AppRole.TENANT_ADMIN.equals(user.getRole()) && Boolean.TRUE.equals(user.getIsActive()) && activeAdmins() <= 1)
            throw ApiException.conflict("last_admin", "This is the last active tenant admin — make someone else an admin first");
        user.setIsActive(false);
        users.save(user);
        refreshTokens.findByUserIdAndIsRevokedFalse(userId).forEach(rt -> {
            rt.setIsRevoked(true);
            rt.setRevokedAt(Instant.now());
            rt.setRevokedReason("admin_deactivate");
            refreshTokens.save(rt);
        });
    }

    @Transactional
    public UserDto reactivate(Integer id) {
        User u = users.findById(id)
            .orElseThrow(() -> ApiException.notFound("User not found: " + id));
        u.setIsActive(true);
        return toDto(users.save(u));
    }

    @Transactional
    public UserDto updateRole(Integer id, String role) {
        User u = users.findById(id)
            .orElseThrow(() -> ApiException.notFound("User not found: " + id));
        if (role == null || roles.findByCodeAndIsActiveTrue(role).isEmpty()) throw ApiException.badRequest("Invalid role: " + role);
        if (AppRole.TENANT_ADMIN.equals(u.getRole()) && !AppRole.TENANT_ADMIN.equals(role)
                && Boolean.TRUE.equals(u.getIsActive()) && activeAdmins() <= 1)
            throw ApiException.conflict("last_admin", "This is the last active tenant admin — make someone else an admin first");
        u.setRole(role);
        return toDto(users.save(u));
    }

    private long activeAdmins() {
        return users.findByRoleAndIsActiveTrue(AppRole.TENANT_ADMIN).size();
    }

    /** Set (or clear) a user's manager — the escalation target for level-2 notifications. */
    public UserDto updateManager(Integer id, Integer managerUserId) {
        User u = users.findById(id)
            .orElseThrow(() -> ApiException.notFound("User not found: " + id));
        if (managerUserId != null) {
            if (managerUserId.equals(id))
                throw ApiException.badRequest("A user cannot be their own manager");
            if (!users.existsById(managerUserId))
                throw ApiException.badRequest("Manager not found: " + managerUserId);
        }
        u.setManagerUserId(managerUserId);
        return toDto(users.save(u));
    }

    private UserDto toDto(User u) {
        return toDto(u, false);
    }

    private String roleName(String code) {
        if (code == null) return null;
        return roles.findByCode(code).map(com.atheris.compliance.tenant.backend.modules.users.entity.Role::getName).orElse(code);
    }

    private UserDto toDto(User u, boolean withAccess) {
        String managerName = u.getManagerUserId() == null ? null
            : users.findById(u.getManagerUserId()).map(User::getFullName).orElse(null);
        return UserDto.builder()
            .userId(u.getUserId()).email(u.getEmail()).fullName(u.getFullName())
            .jobTitle(u.getJobTitle()).department(u.getDepartment()).role(u.getRole())
            .roleName(roleName(u.getRole()))
            .scope(u.getScope())
            .managerUserId(u.getManagerUserId()).managerName(managerName)
            .isActive(u.getIsActive()).inviteStatus(u.getInviteStatus())
            .isBreakGlass(u.getIsBreakGlass())
            .lastLoginAt(u.getLastLoginAt()).invitedAt(u.getInvitedAt())
            .screenAccess(withAccess ? screenAccessService.effectiveKeys(u) : java.util.Map.of())
            .build();
    }

    private String generateToken() {
        byte[] b = new byte[96];
        new SecureRandom().nextBytes(b);
        return HexFormat.of().formatHex(b);
    }

    private String sha256(String s) {
        try {
            return HexFormat.of().formatHex(
                java.security.MessageDigest.getInstance("SHA-256")
                    .digest(s.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException e) {
            // SHA-256 is mandatory on every JVM; this is a genuine server fault.
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
