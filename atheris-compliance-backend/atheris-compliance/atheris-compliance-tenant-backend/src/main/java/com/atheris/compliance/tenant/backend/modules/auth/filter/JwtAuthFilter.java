package com.atheris.compliance.tenant.backend.modules.auth.filter;

import com.atheris.compliance.tenant.backend.modules.auth.service.JwtService;
import com.atheris.compliance.tenant.backend.modules.users.entity.User;
import com.atheris.compliance.tenant.backend.modules.users.repository.UserRepository;
import com.atheris.compliance.tenant.backend.modules.users.service.ScreenAccessService;
import com.atheris.compliance.tenant.backend.shared.rbac.ScreenAccess;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final ScreenAccessService screenAccessService;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (!StringUtils.hasText(header) || !header.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        try {
            String token = header.substring(7);
            Integer userId = jwtService.validateToken(token);
            if (userId != null) {
                User user = userRepository.findById(userId).orElse(null);
                if (user != null && user.getIsActive()) {
                    List<GrantedAuthority> authorities = new ArrayList<>();
                    authorities.add(new SimpleGrantedAuthority("ROLE_" + user.getRole()));
                    if (screenAccessService.isAdmin(user)) {
                        authorities.add(new SimpleGrantedAuthority("PERM_ADMIN"));
                    }
                    screenAccessService.effective(user).forEach((screen, access) -> {
                        if (access != ScreenAccess.NONE) {
                            authorities.add(new SimpleGrantedAuthority(
                                "PERM_" + access.name() + "_" + screen.name()));
                        }
                    });
                    var auth = new UsernamePasswordAuthenticationToken(user, null, authorities);
                    SecurityContextHolder.getContext().setAuthentication(auth);
                }
            }
        } catch (Exception ignored) {}

        filterChain.doFilter(request, response);
    }
}
