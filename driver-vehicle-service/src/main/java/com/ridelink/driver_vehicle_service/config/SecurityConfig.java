package com.ridelink.driver_vehicle_service.config;

import com.ridelink.driver_vehicle_service.security.JsonSecurityErrorHandlers;
import com.ridelink.driver_vehicle_service.security.JwtAuthenticationFilter;
import com.ridelink.driver_vehicle_service.security.JwtService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, JwtService jwtService) throws Exception {
        // The filter is created here (not a @Component) so it is only registered in the security chain.
        JwtAuthenticationFilter jwtFilter = new JwtAuthenticationFilter(jwtService);

        http
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint(JsonSecurityErrorHandlers.unauthorized())
                .accessDeniedHandler(JsonSecurityErrorHandlers.forbidden()))
            .authorizeHttpRequests(auth -> auth
                // API documentation
                .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                // Driver profile management
                .requestMatchers(HttpMethod.POST, "/api/drivers").hasAnyRole("DRIVER", "ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/drivers").hasRole("ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/api/drivers/*").hasRole("ADMIN")
                // Operational updates
                .requestMatchers(HttpMethod.PATCH, "/api/drivers/*/availability", "/api/drivers/*/location")
                    .hasAnyRole("DRIVER", "ADMIN")
                // Lookups used by other services / passengers (any authenticated user)
                .requestMatchers(HttpMethod.GET, "/api/drivers/available", "/api/drivers/*").authenticated()
                .anyRequest().authenticated())
            .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
