package com.slecic.slecic_management.security.auth;

import com.slecic.slecic_management.security.audit.SecurityAuditService;
import java.util.*;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.*;
import org.springframework.security.authentication.*;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.session.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.*;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.*;
import org.springframework.security.web.session.ConcurrentSessionFilter;
import org.springframework.web.cors.*;

@Configuration
@EnableMethodSecurity
@EnableConfigurationProperties(SecuritySettings.class)
@org.springframework.scheduling.annotation.EnableScheduling
public class SecurityConfiguration {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    AuthenticationManager authenticationManager(
        org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration configuration
    ) throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    SessionRegistry sessionRegistry() {
        return new SessionRegistryImpl();
    }

    @Bean
    org.springframework.security.web.session.HttpSessionEventPublisher httpSessionEventPublisher() {
        return new org.springframework.security.web.session.HttpSessionEventPublisher();
    }

    @Bean
    FilterRegistrationBean<CurrentUserRefreshFilter> disableContainerRefreshFilter(
        CurrentUserRefreshFilter filter
    ) {
        FilterRegistrationBean<CurrentUserRefreshFilter> bean = new FilterRegistrationBean<>(
            filter
        );
        bean.setEnabled(false);
        return bean;
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(SecuritySettings settings) {
        CorsConfiguration c = new CorsConfiguration();
        c.setAllowedOrigins(
            Arrays.stream(settings.getAllowedOrigins().split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList()
        );
        c.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        c.setAllowedHeaders(List.of("Content-Type", "X-XSRF-TOKEN", "Accept"));
        c.setExposedHeaders(List.of("X-Request-Id"));
        c.setAllowCredentials(true);
        c.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource s = new UrlBasedCorsConfigurationSource();
        s.registerCorsConfiguration("/api/**", c);
        return s;
    }

    @Bean
    SecurityFilterChain securityFilterChain(
        HttpSecurity http,
        SecurityContextRepository repository,
        SessionRegistry sessions,
        CorsConfigurationSource cors,
        CurrentUserRefreshFilter refresh,
        SecurityAuditService audit
    ) throws Exception {
        CookieCsrfTokenRepository csrf = CookieCsrfTokenRepository.withHttpOnlyFalse();
        csrf.setCookiePath("/");
        http.cors(c -> c.configurationSource(cors))
            .csrf(c ->
                c
                    .csrfTokenRepository(csrf)
                    .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
            )
            .securityContext(c -> c.securityContextRepository(repository).requireExplicitSave(true))
            .sessionManagement(c ->
                c
                    .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                    .sessionFixation(f -> f.changeSessionId())
            )
            .authorizeHttpRequests(a ->
                a
                    .requestMatchers(
                        "/api/health",
                        "/api/v1/auth/csrf",
                        "/api/v1/auth/login",
                        "/api/v1/auth/forgot-password",
                        "/api/v1/auth/reset-password"
                    )
                    .permitAll()
                    .requestMatchers("/error")
                    .permitAll()
                    .anyRequest()
                    .authenticated()
            )
            .exceptionHandling(e ->
                e
                    .authenticationEntryPoint((req, res, ex) -> {
                        res.setStatus(401);
                        res.setContentType("application/json");
                        res.getWriter().write("{\"error\":\"Authentication required\"}");
                    })
                    .accessDeniedHandler((req, res, ex) -> {
                        res.setStatus(403);
                        res.setContentType("application/json");
                        res.getWriter().write("{\"error\":\"Access denied\"}");
                    })
            )
            .logout(l ->
                l
                    .logoutUrl("/api/v1/auth/logout")
                    .invalidateHttpSession(true)
                    .clearAuthentication(true)
                    .deleteCookies("JSESSIONID")
                    .logoutSuccessHandler((req, res, auth) -> {
                        if (auth != null && auth.getPrincipal() instanceof CurrentPrincipal p) {
                            try {
                                audit.record(
                                    "LOGOUT",
                                    p.accountId(),
                                    p.accountId(),
                                    p.employeeId(),
                                    null
                                );
                            } catch (RuntimeException ignored) {}
                        }
                        res.setStatus(204);
                    })
            )
            .formLogin(f -> f.disable())
            .httpBasic(b -> b.disable())
            .rememberMe(r -> r.disable());
        http.addFilterBefore(
            refresh,
            org.springframework.security.web.access.intercept.AuthorizationFilter.class
        );
        http.addFilterAt(
            new ConcurrentSessionFilter(sessions, event -> {
                var res = event.getResponse();
                res.setStatus(401);
                res.setContentType("application/json");
                res.getWriter().write("{\"error\":\"Session expired\"}");
            }),
            ConcurrentSessionFilter.class
        );
        return http.build();
    }
}
