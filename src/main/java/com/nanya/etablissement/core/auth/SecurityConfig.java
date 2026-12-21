package com.nanya.etablissement.core.auth;

import com.nanya.etablissement.core.identity.AccountRepository;
import com.nanya.etablissement.core.identity.MembershipRepository;
import com.nanya.etablissement.core.identity.PermissionRegistry;
import com.nanya.etablissement.core.org.EstablishmentRepository;
import com.nanya.etablissement.core.tenancy.TenantFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import tools.jackson.databind.ObjectMapper;

import java.util.Arrays;
import java.util.List;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Value("${nanya.cors.allowed-origins}")
    private String allowedOrigins;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtService jwt, AccountRepository accounts,
                                                   EstablishmentRepository establishments, MembershipRepository memberships,
                                                   PermissionRegistry permissions, ObjectMapper json,
                                                   com.nanya.etablissement.core.org.Installation installation,
                                                   com.nanya.etablissement.core.admin.Administrators administrators) throws Exception {
        var jwtFilter = new JwtAuthenticationFilter(jwt, accounts);
        var tenantFilter = new TenantFilter(establishments, memberships, permissions, json, installation, administrators);
        var editionFilter = new com.nanya.etablissement.core.org.EditionFilter(installation, json);
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(c -> c.configurationSource(corsConfigurationSource()))
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/signup/**").permitAll()
                        .requestMatchers("/api/public/**", "/api/payments/webhooks/**").permitAll()
                        // Gate scanners: authenticated by their own device key, checked by DeviceScanController.
                        .requestMatchers(HttpMethod.POST, "/api/access/device/scan").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/countries").permitAll()
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .requestMatchers("/actuator/health", "/error").permitAll()
                        // The web application itself (HTML, scripts, images): everything outside /api and /actuator.
                        .requestMatchers(request -> {
                            String path = request.getRequestURI();
                            return !path.startsWith("/api/") && !path.startsWith("/actuator") && !path.startsWith("/v3/");
                        }).permitAll()
                        .anyRequest().authenticated())
                .addFilterBefore(editionFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(tenantFilter, JwtAuthenticationFilter.class);
        return http.build();
    }

    /** bcrypt by default, and able to read other formats if passwords are imported later. */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(Arrays.stream(allowedOrigins.split(",")).map(String::trim).toList());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
