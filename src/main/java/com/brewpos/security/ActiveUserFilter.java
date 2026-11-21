package com.brewpos.security;

import com.brewpos.domain.StaffUser;
import com.brewpos.repo.StaffUserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Re-checks the logged-in person on every request:
 * <ul>
 *   <li>deactivating someone or changing their role takes effect immediately, not when their session
 *       expires (up to 12 hours);</li>
 *   <li>a person whose password must be changed (new account, or reset by the owner) can use nothing in the
 *       API except changing the password, looking at who they are, and logging out. This is enforced here on
 *       the server, so it cannot be skipped by calling the API directly.</li>
 * </ul>
 */
public class ActiveUserFilter extends OncePerRequestFilter {
    static final String PASSWORD_CODE = "PASSWORD_CHANGE_REQUIRED";
    private static final Set<String> ALLOWED_WHILE_PASSWORD_MUST_CHANGE = Set.of(
            "/api/auth/me", "/api/auth/config", "/api/auth/change-password", "/api/auth/logout");

    private final StaffUserRepository staff;

    public ActiveUserFilter(StaffUserRepository staff) {
        this.staff = staff;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
            StaffUser u = staff.findByUsername(auth.getName()).orElse(null);
            boolean ok = u != null && u.isActive() && auth.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_" + u.getRole().name()));
            if (!ok) {
                SecurityContextHolder.clearContext();
                HttpSession session = req.getSession(false);
                if (session != null) session.invalidate();
            } else if (u.isMustChangePassword() && blocked(req.getRequestURI())) {
                res.setStatus(HttpServletResponse.SC_FORBIDDEN);
                res.setContentType("application/json");
                res.setCharacterEncoding(StandardCharsets.UTF_8.name());
                res.getWriter().write("{\"message\":\"Choose a new password before continuing\",\"code\":\""
                        + PASSWORD_CODE + "\"}");
                return;
            }
        }
        chain.doFilter(req, res);
    }

    private static boolean blocked(String path) {
        return path.startsWith("/api/") && !ALLOWED_WHILE_PASSWORD_MUST_CHANGE.contains(path);
    }
}
