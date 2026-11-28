package com.anywhereworks.reviews.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/** Resolves the bearer token to an account id; every tenant query is scoped by it. */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    public static final String ACCOUNT_ID_ATTR = "currentAccountId";

    private final TokenService tokenService;

    public AuthInterceptor(TokenService tokenService) {
        this.tokenService = tokenService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            return true; // CORS preflight
        }
        String token = null;
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            token = header.substring(7).trim();
        } else if ("/api/events".equals(request.getRequestURI())) {
            token = request.getParameter("token"); // EventSource can't send headers
        }
        if (token != null) {
            var accountId = tokenService.resolve(token);
            if (accountId.isPresent()) {
                request.setAttribute(ACCOUNT_ID_ATTR, accountId.get());
                return true;
            }
        }
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json");
        response.getWriter().write("{\"error\":\"unauthorized\"}");
        return false;
    }
}
