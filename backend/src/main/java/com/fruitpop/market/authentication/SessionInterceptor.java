package com.fruitpop.market.authentication;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class SessionInterceptor implements HandlerInterceptor {
    private final StaffSessions sessions;
    public SessionInterceptor(StaffSessions sessions) { this.sessions = sessions; }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        request.setAttribute(StaffPrincipal.ATTRIBUTE, sessions.authenticate(BearerTokens.read(request)));
        return true;
    }
}
