package com.dbu.noncafe.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Component;

@Component
public class SessionService {
    private final SecurityContextRepository repository;

    public SessionService(SecurityContextRepository repository) {
        this.repository = repository;
    }

    /** Student login: called only after a successful OTP verification. */
    public void establish(AuthenticatedUser user, HttpServletRequest req, HttpServletResponse res) {
        establish((Object) user, user.roles(), req, res);
    }

    /** Staff login: called only after password AND email code were verified. */
    public void establish(StaffPrincipal staff, HttpServletRequest req, HttpServletResponse res) {
        establish((Object) staff, java.util.List.of("ROLE_" + staff.role()), req, res);
    }

    /** Replaces the principal in the current session (e.g. after a staff password change). */
    public void refresh(StaffPrincipal staff, HttpServletRequest req, HttpServletResponse res) {
        var auth = UsernamePasswordAuthenticationToken.authenticated(staff, null,
                java.util.List.of(new SimpleGrantedAuthority("ROLE_" + staff.role())));
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
        repository.saveContext(context, req, res);
    }

    private void establish(Object principal, java.util.List<String> roles, HttpServletRequest req, HttpServletResponse res) {
        // Session-fixation defence: never keep a session id that existed before login.
        if (req.getSession(false) != null) {
            req.changeSessionId();
        }
        var authorities = roles.stream().map(SimpleGrantedAuthority::new).toList();
        var auth = UsernamePasswordAuthenticationToken.authenticated(principal, null, authorities);
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
        repository.saveContext(context, req, res);
    }

    public void terminate(HttpServletRequest req) {
        SecurityContextHolder.clearContext();
        HttpSession session = req.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }
}
