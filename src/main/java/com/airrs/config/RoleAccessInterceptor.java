package com.airrs.config;

import java.util.Objects;
import java.util.Optional;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import org.springframework.web.servlet.HandlerInterceptor;

import com.airrs.model.Role;
import com.airrs.model.User;
import com.airrs.model.exception.UnauthorizedAccessException;
import com.airrs.repository.UserRepository;

/**
 * Protects staff URL trees by resolving the session user and enforcing the route's required role.
 */
public class RoleAccessInterceptor implements HandlerInterceptor {

    private final UserRepository userRepository;

    public RoleAccessInterceptor(UserRepository userRepository) {
        this.userRepository = Objects.requireNonNull(userRepository, "User repository must not be null.");
    }

    @Override
    public boolean preHandle(
            HttpServletRequest request,
            HttpServletResponse response,
            Object handler) throws Exception {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        Role requiredRole = path.startsWith("/authority/") ? Role.AUTHORITY : Role.ADMIN;
        HttpSession session = request.getSession(false);
        if (session == null) {
            return redirectToLogin(response);
        }

        Object userIdValue = session.getAttribute(StaffSession.USER_ID);
        Object roleValue = session.getAttribute(StaffSession.ROLE);
        if (!(userIdValue instanceof String userId) || !(roleValue instanceof String sessionRole)) {
            return redirectToLogin(response);
        }

        Optional<User> optionalUser = userRepository.findById(userId);
        if (optionalUser.isEmpty()
                || !optionalUser.get().isEnabled()
                || !optionalUser.get().isLoggedIn()) {
            session.invalidate();
            return redirectToLogin(response);
        }

        User user = optionalUser.get();
        if (!user.getRole().name().equals(sessionRole) || user.getRole() != requiredRole) {
            throw new UnauthorizedAccessException("Your staff role cannot access this page.");
        }
        request.setAttribute(StaffSession.AUTHENTICATED_USER, user);
        return true;
    }

    private static boolean redirectToLogin(HttpServletResponse response) throws Exception {
        response.sendRedirect("/login");
        return false;
    }
}
