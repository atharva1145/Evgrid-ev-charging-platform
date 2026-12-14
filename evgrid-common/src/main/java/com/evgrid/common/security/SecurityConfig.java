package com.evgrid.common.security;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtFilter;
    private final boolean securityEnabled;

    public SecurityConfig(
            JwtAuthenticationFilter jwtFilter,
            @Value("${evgrid.security.enabled:true}") boolean securityEnabled) {
        this.jwtFilter = jwtFilter;
        this.securityEnabled = securityEnabled;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS));

        if (!securityEnabled) {
            http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
            return http.build();
        }

        http
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, authEx) ->
                                res.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Authentication required (Bearer JWT)"))
                        .accessDeniedHandler((req, res, accessEx) ->
                                res.sendError(HttpServletResponse.SC_FORBIDDEN, "Insufficient role privileges"))
                )
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/", "/index.html", "/assets/**", "/favicon.ico").permitAll()
                        .requestMatchers("/api/auth/**", "/ws/**", "/ocpp/**", "/actuator/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/stations/**", "/api/connectors/**").permitAll()
                        // Operator-only endpoints
                        .requestMatchers(HttpMethod.POST,
                                "/api/stations",
                                "/api/stations/*/charging-points",
                                "/api/charging-points/*/connectors",
                                "/api/stations/import/open-charge-map",
                                "/api/payments/*/refund").hasRole("OPERATOR")
                        .requestMatchers(HttpMethod.PATCH,
                                "/api/stations/*/status",
                                "/api/connectors/*/status").hasRole("OPERATOR")
                        .requestMatchers(HttpMethod.GET,
                                "/api/analytics/**",
                                "/api/outbox/**").hasRole("OPERATOR")
                        // Driver or Operator authenticated endpoints
                        .requestMatchers("/api/**").hasAnyRole("DRIVER", "OPERATOR")
                        .anyRequest().permitAll()
                )
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
