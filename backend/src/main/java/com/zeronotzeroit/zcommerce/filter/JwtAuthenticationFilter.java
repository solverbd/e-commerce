package com.zeronotzeroit.zcommerce.filter;

import com.zeronotzeroit.zcommerce.authentication.BearerTokens;
import com.zeronotzeroit.zcommerce.authentication.StaffSessions;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.ArrayList;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.server.ResponseStatusException;

/** Registered only in the API security chain. Guest paths have a separate receipt/thread credential domain. */
public final class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final StaffSessions sessions;
    private final RequestMatcher guest;
    private final SecurityErrors errors;
    public JwtAuthenticationFilter(StaffSessions sessions, RequestMatcher guest, SecurityErrors errors) {
        this.sessions = sessions; this.guest = guest; this.errors = errors;
    }
    @Override protected boolean shouldNotFilter(HttpServletRequest request) { return guest.matches(request); }

    @Override protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        if (req.getHeader("Authorization") != null) {
            try {
                var principal = sessions.authenticate(BearerTokens.read(req));
                var roles = new ArrayList<SimpleGrantedAuthority>();
                roles.add(new SimpleGrantedAuthority("ROLE_" + principal.role().name()));
                principal.permissions().forEach(f -> roles.add(new SimpleGrantedAuthority("feature:" + f)));
                var context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(principal, null, roles));
                SecurityContextHolder.setContext(context);
            } catch (ResponseStatusException e) {
                if (e.getStatusCode().value() != 401) throw e;
                errors.unauthorized(req, res);
                return;
            }
        }
        chain.doFilter(req, res);
    }
}
