package com.atheris.compliance.tenant.backend.modules.users.filter;

import com.atheris.compliance.tenant.backend.modules.users.entity.User;
import com.atheris.compliance.tenant.backend.modules.users.service.ScreenAccessService;
import com.atheris.compliance.tenant.backend.shared.rbac.Screen;
import com.atheris.compliance.tenant.backend.shared.rbac.ScreenAccess;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class ScreenAccessFilter extends OncePerRequestFilter {

    private static final String FORBIDDEN_BODY =
        "{\"error\":\"forbidden\",\"message\":\"You do not have permission to view this screen.\"}";

    private final ScreenAccessService screenAccessService;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof User user) {
            Screen screen = screenFor(request.getRequestURI());
            if (screen != null && !screenAccessService.isAdmin(user)) {
                boolean safe = isSafe(request.getMethod());
                ScreenAccess access = screenAccessService.accessFor(user, screen);
                boolean allowed = safe ? access.canRead() : access.canWrite();
                if (!allowed) {
                    writeJson(response);
                    return;
                }
            }
        }
        filterChain.doFilter(request, response);
    }

    private static boolean isSafe(String method) {
        return "GET".equals(method) || "HEAD".equals(method) || "OPTIONS".equals(method);
    }

    private static Screen screenFor(String path) {
        if (path == null) return null;
        if (path.startsWith("/api/v1/obligations") || path.startsWith("/api/v1/requirements")) return Screen.OBLIGATIONS;
        if (path.startsWith("/api/v1/controls") || path.startsWith("/api/v1/control-tests")) return Screen.CONTROLS;
        if (path.startsWith("/api/v1/returns")) return Screen.RETURNS;
        if (path.startsWith("/api/v1/findings")) return Screen.FINDINGS;
        if (path.startsWith("/api/v1/acts")) return Screen.ACTS;
        if (path.startsWith("/api/v1/compliance-sources")) return Screen.SOURCES;
        if (path.startsWith("/api/v1/regulators")) return Screen.REGULATORS;
        if (path.startsWith("/api/v1/sanctions")) return Screen.SANCTIONS;
        if (path.startsWith("/api/v1/screening")) return Screen.SCREENING;
        if (path.startsWith("/api/v1/evidence")) return Screen.EVIDENCE;
        if (path.startsWith("/api/v1/assessments") || path.startsWith("/api/v1/assessment-questions")
            || path.startsWith("/api/v1/assessment-templates") || path.startsWith("/api/v1/assessment-adoptions")
            || path.startsWith("/api/v1/assessment-campaigns") || path.startsWith("/api/v1/assessment-instances")) return Screen.ASSESSMENTS;
        if (path.startsWith("/api/v1/reports")) return Screen.REPORTS;
        if (path.startsWith("/api/v1/audit")) return Screen.AUDIT_TRAIL;
        if (path.startsWith("/api/v1/review")) return Screen.REVIEW_INBOX;
        return null;
    }

    private static void writeJson(HttpServletResponse res) throws IOException {
        if (res.isCommitted()) return;
        res.setStatus(HttpServletResponse.SC_FORBIDDEN);
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        res.setCharacterEncoding("UTF-8");
        res.getWriter().write(FORBIDDEN_BODY);
    }
}
