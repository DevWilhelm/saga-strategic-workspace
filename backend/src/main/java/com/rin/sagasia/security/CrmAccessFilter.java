package com.rin.sagasia.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Leave-only users (SPEC.md, section 10) may use Leave, Documents (section 11), Work Plan (section 12), their own profile and sign-in, and
 * upload or open their own leave attachments. Every other API request from them is refused here, whatever the screen shows. The user
 * is loaded from the database on each request, so a change of access applies at once.
 */
@Component
public class CrmAccessFilter extends OncePerRequestFilter {

    static final String MESSAGE = "Your account has Leave access only.";

    private static final Pattern OWN_FILE = Pattern.compile("^/api/files/[0-9a-fA-F-]{36}/(download|view)$");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal user && !user.isCrmAccess()
                && !allowedForLeaveOnly(request.getMethod(), request.getRequestURI())) {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("status", HttpStatus.FORBIDDEN.value());
            body.put("error", "Forbidden");
            body.put("message", MESSAGE);
            body.put("timestamp", Instant.now().toString());
            response.setStatus(HttpStatus.FORBIDDEN.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            new ObjectMapper().writeValue(response.getOutputStream(), body);
            return;
        }
        chain.doFilter(request, response);
    }

    static boolean allowedForLeaveOnly(String method, String path) {
        if (!path.startsWith("/api/")) {
            return true;   // not an API call (health check, API docs when enabled)
        }
        if (path.startsWith("/api/auth/") || path.equals("/api/me") || path.startsWith("/api/me/")
                || path.equals("/api/leave") || path.startsWith("/api/leave/")
                // Documents module (SPEC.md, section 11): for everyone.
                || path.equals("/api/documents") || path.startsWith("/api/documents/")
                // Work Plan (SPEC.md, section 12): for everyone.
                || path.startsWith("/api/work/")) {
            return true;
        }
        // D7: leave attachments. FileController checks that a leave-only user opens only their own files.
        if ("POST".equals(method) && path.equals("/api/files/upload")) {
            return true;
        }
        return "GET".equals(method) && OWN_FILE.matcher(path).matches();
    }
}
