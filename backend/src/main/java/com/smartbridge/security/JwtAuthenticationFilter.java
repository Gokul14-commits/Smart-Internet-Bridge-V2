package com.smartbridge.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger log =
        LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    private final JwtService jwtService;

    public JwtAuthenticationFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        String header = request.getHeader("Authorization");

        if (header == null || !header.startsWith("Bearer ")) {
            log.warn("JWT header missing or invalid format. Path: {}",
                request.getRequestURI());
            filterChain.doFilter(request, response);
            return;
        }

        try {
            String token = header.substring(7);
            Claims claims = jwtService.validateToken(token);

            String email = claims.getSubject();
            String role = claims.get("role", String.class);

            if (email == null || role == null) {
                log.warn("JWT claims missing. Path: {}",
                    request.getRequestURI());
                response.sendError(401, "Invalid token");
                return;
            }

            var authentication =
                new UsernamePasswordAuthenticationToken(
                    email,
                    null,
                    List.of(new SimpleGrantedAuthority("ROLE_" + role))
                );

            SecurityContextHolder.getContext()
                .setAuthentication(authentication);

            log.info("JWT validation successful. Path: {}",
                request.getRequestURI());

        } catch (JwtException | IllegalArgumentException exception) {
            SecurityContextHolder.clearContext();
            log.warn("JWT validation failed. Path: {}, Reason: {}",
                request.getRequestURI(),
                exception.getClass().getSimpleName());

            response.sendError(401, "Invalid or expired token");
            return;
        }

        filterChain.doFilter(request, response);

        var finalAuth = SecurityContextHolder.getContext().getAuthentication();
        log.info(
            "JWT request completed. Path: {}, Status: {}, Authenticated: {}",
            request.getRequestURI(),
            response.getStatus(),
            finalAuth != null && finalAuth.isAuthenticated()
        );
    }
}
