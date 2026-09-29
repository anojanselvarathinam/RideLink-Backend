package com.ridelink.driver_vehicle_service.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/**
 * Reads "Authorization: Bearer <jwt>", validates it and populates the security context.
 * Expected claims: "sub" = user id, "role" = PASSENGER | DRIVER | ADMIN (or "roles" as a list).
 * Invalid or missing tokens leave the request unauthenticated; the security config then returns 401.
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;

    public JwtAuthenticationFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");

        if (header != null && header.startsWith(BEARER_PREFIX)) {
            String token = header.substring(BEARER_PREFIX.length()).trim();
            try {
                Claims claims = jwtService.parse(token);
                List<GrantedAuthority> authorities = extractAuthorities(claims);
                UsernamePasswordAuthenticationToken authentication =
                        new UsernamePasswordAuthenticationToken(claims.getSubject(), null, authorities);
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } catch (JwtException | IllegalArgumentException ex) {
                SecurityContextHolder.clearContext();
            }
        }

        chain.doFilter(request, response);
    }

    private List<GrantedAuthority> extractAuthorities(Claims claims) {
        Object roleClaim = claims.get("role");
        if (roleClaim == null) {
            roleClaim = claims.get("roles");
        }

        List<GrantedAuthority> authorities = new ArrayList<>();
        if (roleClaim instanceof String role) {
            authorities.add(toAuthority(role));
        } else if (roleClaim instanceof Collection<?> roles) {
            for (Object role : roles) {
                if (role != null) {
                    authorities.add(toAuthority(role.toString()));
                }
            }
        }
        return authorities;
    }

    private GrantedAuthority toAuthority(String role) {
        String normalised = role.trim().toUpperCase(Locale.ROOT);
        if (!normalised.startsWith("ROLE_")) {
            normalised = "ROLE_" + normalised;
        }
        return new SimpleGrantedAuthority(normalised);
    }
}
