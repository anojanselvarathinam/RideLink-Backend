package com.ridelink.driver_vehicle_service.security;

import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static com.ridelink.driver_vehicle_service.security.JwtServiceTest.SECRET;
import static com.ridelink.driver_vehicle_service.security.JwtServiceTest.key;
import static org.junit.jupiter.api.Assertions.*;

class JwtAuthenticationFilterTest {

    private JwtAuthenticationFilter filter;
    private MockHttpServletRequest request;
    private MockHttpServletResponse response;
    private MockFilterChain chain;

    @BeforeEach
    void setUp() {
        filter = new JwtAuthenticationFilter(new JwtService(SECRET));
        request = new MockHttpServletRequest();
        response = new MockHttpServletResponse();
        chain = new MockFilterChain();
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private Set<String> authorities(Authentication auth) {
        return auth.getAuthorities().stream().map(a -> a.getAuthority()).collect(Collectors.toSet());
    }

    @Test
    void validToken_ShouldAuthenticateWithRolePrefix() throws Exception {
        String token = Jwts.builder().subject("7").claim("role", "driver").signWith(key(SECRET)).compact();
        request.addHeader("Authorization", "Bearer " + token);

        filter.doFilter(request, response, chain);

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(auth);
        assertEquals("7", auth.getName());
        assertEquals(Set.of("ROLE_DRIVER"), authorities(auth));
        assertNotNull(chain.getRequest(), "request must continue down the chain");
    }

    @Test
    void rolesListClaim_ShouldMapAllRoles() throws Exception {
        String token = Jwts.builder().subject("7").claim("roles", List.of("ADMIN", "ROLE_DRIVER"))
                .signWith(key(SECRET)).compact();
        request.addHeader("Authorization", "Bearer " + token);

        filter.doFilter(request, response, chain);

        assertEquals(Set.of("ROLE_ADMIN", "ROLE_DRIVER"),
                authorities(SecurityContextHolder.getContext().getAuthentication()));
    }

    @Test
    void missingHeader_ShouldLeaveRequestUnauthenticated() throws Exception {
        filter.doFilter(request, response, chain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        assertNotNull(chain.getRequest());
    }

    @Test
    void nonBearerHeader_ShouldLeaveRequestUnauthenticated() throws Exception {
        request.addHeader("Authorization", "Basic dXNlcjpwYXNz");

        filter.doFilter(request, response, chain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void tamperedToken_ShouldLeaveRequestUnauthenticated() throws Exception {
        String token = Jwts.builder().subject("7").claim("role", "ADMIN")
                .signWith(key("another-secret-another-secret-123456")).compact();
        request.addHeader("Authorization", "Bearer " + token);

        filter.doFilter(request, response, chain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void expiredToken_ShouldLeaveRequestUnauthenticated() throws Exception {
        String token = Jwts.builder().subject("7").claim("role", "DRIVER")
                .expiration(new Date(System.currentTimeMillis() - 60_000))
                .signWith(key(SECRET)).compact();
        request.addHeader("Authorization", "Bearer " + token);

        filter.doFilter(request, response, chain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void tokenWithoutRole_ShouldAuthenticateWithNoAuthorities() throws Exception {
        String token = Jwts.builder().subject("7").signWith(key(SECRET)).compact();
        request.addHeader("Authorization", "Bearer " + token);

        filter.doFilter(request, response, chain);

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(auth);
        assertTrue(auth.getAuthorities().isEmpty());
    }
}
