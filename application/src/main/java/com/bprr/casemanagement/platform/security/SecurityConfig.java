package com.bprr.casemanagement.platform.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

import static com.bprr.casemanagement.shared.Roles.ADMIN;
import static com.bprr.casemanagement.shared.Roles.CASE_WORKER;
import static com.bprr.casemanagement.shared.Roles.SUPERVISOR;
import static com.bprr.casemanagement.shared.Roles.VIEWER;

/**
 * Who may call what.
 *
 * <table>
 *   <tr><th>Endpoint</th><th>Roles</th></tr>
 *   <tr><td>health, info, prometheus, Swagger</td><td>anyone</td></tr>
 *   <tr><td>/api/v1/notifications/**</td><td>any logged-in user (own notifications only)</td></tr>
 *   <tr><td>/api/v1/reports/**</td><td>SUPERVISOR, ADMIN</td></tr>
 *   <tr><td>PATCH /cases/{id}/assignment, any DELETE</td><td>SUPERVISOR, ADMIN</td></tr>
 *   <tr><td>other POST / PUT / PATCH</td><td>CASE_WORKER, SUPERVISOR, ADMIN</td></tr>
 *   <tr><td>other GET</td><td>all four roles</td></tr>
 * </table>
 */
@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http, SecurityProperties properties) throws Exception {
        http
                // Stateless REST API authenticated by token on every request: no session, so no CSRF risk.
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin())) // H2 console (local)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health/**", "/actuator/info", "/actuator/prometheus").permitAll()
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .requestMatchers("/h2-console/**").permitAll()
                        .requestMatchers("/api/v1/notifications/**").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/v1/documents/*/access-history").hasAnyRole(SUPERVISOR, ADMIN)
                        // Notification set-up and delivery history: supervisors read, admins change
                        .requestMatchers(HttpMethod.GET, "/api/v1/notification-templates/**",
                                "/api/v1/notification-triggers/**", "/api/v1/notification-deliveries/**")
                                .hasAnyRole(SUPERVISOR, ADMIN)
                        .requestMatchers("/api/v1/notification-templates/**", "/api/v1/notification-triggers/**",
                                "/api/v1/notification-deliveries/**").hasRole(ADMIN)
                        .requestMatchers("/api/v1/reports/**", "/api/v1/admin/**").hasAnyRole(SUPERVISOR, ADMIN)
                        // SLA: a case's SLA is readable like the case; the rest is for supervisors, changes for admins
                        .requestMatchers(HttpMethod.GET, "/api/v1/sla/cases/**")
                                .hasAnyRole(VIEWER, CASE_WORKER, SUPERVISOR, ADMIN)
                        .requestMatchers(HttpMethod.GET, "/api/v1/sla/**").hasAnyRole(SUPERVISOR, ADMIN)
                        .requestMatchers("/api/v1/sla/**").hasRole(ADMIN)
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/cases/*/assignment").hasAnyRole(SUPERVISOR, ADMIN)
                        .requestMatchers(HttpMethod.POST, "/api/v1/cases/*/assign", "/api/v1/cases/*/reassign")
                                .hasAnyRole(SUPERVISOR, ADMIN)
                        // Reference data: everyone may read it, only admins change categories, workflows and routing
                        .requestMatchers(HttpMethod.GET, "/api/v1/case-categories/**", "/api/v1/case-workflows/**",
                                "/api/v1/routing-rules/**", "/api/v1/teams/**")
                                .hasAnyRole(VIEWER, CASE_WORKER, SUPERVISOR, ADMIN)
                        .requestMatchers("/api/v1/case-categories/**", "/api/v1/case-workflows/**",
                                "/api/v1/routing-rules/**").hasRole(ADMIN)
                        .requestMatchers("/api/v1/teams/**").hasAnyRole(SUPERVISOR, ADMIN)
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/**").hasAnyRole(SUPERVISOR, ADMIN)
                        .requestMatchers(HttpMethod.GET, "/api/v1/**").hasAnyRole(VIEWER, CASE_WORKER, SUPERVISOR, ADMIN)
                        .requestMatchers("/api/v1/**").hasAnyRole(CASE_WORKER, SUPERVISOR, ADMIN)
                        .anyRequest().denyAll());

        switch (properties.mode()) {
            case JWT -> http.oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt ->
                    jwt.jwtAuthenticationConverter(new JwtRoleConverter(properties.rolesClaim()))));
            case BASIC -> http.httpBasic(Customizer.withDefaults());
        }
        return http.build();
    }

    /** Users for {@code app.security.mode=basic}. Never use basic mode in production. */
    @Bean
    UserDetailsService localUsers(SecurityProperties properties) {
        var encoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();
        var users = properties.users().stream()
                .map(u -> User.withUsername(u.username())
                        .password(encoder.encode(u.password()))
                        .roles(u.roles().toArray(String[]::new))
                        .build())
                .toList();
        return new InMemoryUserDetailsManager(users);
    }
}
