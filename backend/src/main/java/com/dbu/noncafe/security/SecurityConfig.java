package com.dbu.noncafe.security;

import com.dbu.noncafe.common.ErrorCode;
import com.dbu.noncafe.common.ErrorResponses;
import com.dbu.noncafe.config.AppProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(SecurityConfig.class);


    @Bean
    SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, AppProperties props, RateLimiter limiter,
                                    ObjectMapper mapper, SecurityContextRepository contextRepository,
                                    Environment env) throws Exception {

        boolean secureCookie = env.getProperty("server.servlet.session.cookie.secure", Boolean.class, true);
        String sameSite = env.getProperty("server.servlet.session.cookie.same-site", "lax");

        // CSRF token lives in a cookie the frontend can read and echo back in the X-XSRF-TOKEN header.
        CookieCsrfTokenRepository csrfRepository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        csrfRepository.setCookieCustomizer(c -> c.secure(secureCookie).sameSite(sameSite).path("/"));

        http
            .csrf(csrf -> csrf
                .csrfTokenRepository(csrfRepository)
                .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler()))
            .cors(cors -> cors.configurationSource(corsSource(props)))
            .securityContext(sc -> sc.securityContextRepository(contextRepository))
            .formLogin(AbstractHttpConfigurer::disable)
            .httpBasic(AbstractHttpConfigurer::disable)
            .logout(AbstractHttpConfigurer::disable)
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/v1/auth/**", "/api/v1/staff/auth/**").permitAll()
                .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                // students
                .requestMatchers("/api/v1/students/**", "/api/v1/registrations/**", "/api/v1/terms/**",
                        "/api/v1/notifications/**").hasRole(Roles.STUDENT)
                // staff (any staff role)
                .requestMatchers("/api/v1/staff/me", "/api/v1/staff/me/**")
                    .hasAnyRole(Roles.CAFE_EMPLOYEE, Roles.CAFE_MANAGER, Roles.FINANCE_EMPLOYEE, Roles.ICT_ADMIN)
                // review (the service re-checks the role; Finance sees approved only and only if enabled)
                .requestMatchers("/api/v1/admin/registrations/*/documents/*").hasAnyRole(Roles.CAFE_EMPLOYEE, Roles.CAFE_MANAGER)
                .requestMatchers("/api/v1/admin/registrations/*/request-correction").hasAnyRole(Roles.CAFE_EMPLOYEE, Roles.CAFE_MANAGER)
                .requestMatchers("/api/v1/admin/registrations/*/decision").hasAnyRole(Roles.CAFE_EMPLOYEE, Roles.CAFE_MANAGER)
                .requestMatchers("/api/v1/admin/registrations/*/sync/retry").hasRole(Roles.CAFE_MANAGER)
                .requestMatchers("/api/v1/admin/registrations/*/bank-verification").hasRole(Roles.FINANCE_EMPLOYEE)
                .requestMatchers("/api/v1/admin/registrations", "/api/v1/admin/registrations/*")
                    .hasAnyRole(Roles.CAFE_EMPLOYEE, Roles.CAFE_MANAGER, Roles.FINANCE_EMPLOYEE)
                // configuration: the policy owner (provisionally CAFE_MANAGER) writes; ICT_ADMIN may read
                .requestMatchers("/api/v1/admin/delegations", "/api/v1/admin/delegations/**").hasRole(Roles.CAFE_MANAGER)
                .requestMatchers(HttpMethod.GET, "/api/v1/admin/periods", "/api/v1/admin/eligibility-rules", "/api/v1/admin/terms")
                    .hasAnyRole(Roles.CAFE_MANAGER, Roles.ICT_ADMIN)
                .requestMatchers("/api/v1/admin/periods", "/api/v1/admin/periods/**", "/api/v1/admin/eligibility-rules",
                        "/api/v1/admin/terms").hasRole(Roles.CAFE_MANAGER)
                // technical accounts: ICT_ADMIN only
                .requestMatchers("/api/v1/admin/staff", "/api/v1/admin/staff/**", "/api/v1/admin/demo/**").hasRole(Roles.ICT_ADMIN)
                .requestMatchers("/api/v1/admin/audit").hasAnyRole(Roles.CAFE_MANAGER, Roles.ICT_ADMIN)
                .requestMatchers("/api/v1/admin/reports", "/api/v1/admin/reports/**").hasAnyRole(Roles.CAFE_MANAGER, Roles.FINANCE_EMPLOYEE)
                .anyRequest().denyAll())   // deny by default: a route nobody listed is closed, not open
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((req, res, e) ->
                    ErrorResponses.write(res, mapper, ErrorCode.UNAUTHORIZED, req.getRequestURI()))
                .accessDeniedHandler((req, res, e) -> {
                    // e.g. MissingCsrfTokenException / InvalidCsrfTokenException: the class name says WHY, without any secret
                    log.warn("Access denied {} {}: {}", req.getMethod(), req.getRequestURI(), e.getClass().getSimpleName());
                    ErrorResponses.write(res, mapper, ErrorCode.FORBIDDEN, req.getRequestURI());
                }))
            .headers(h -> h
                .frameOptions(fo -> fo.deny())
                .contentTypeOptions(Customizer.withDefaults())
                .referrerPolicy(r -> r.policy(ReferrerPolicy.NO_REFERRER))
                .httpStrictTransportSecurity(hsts -> hsts.includeSubDomains(true).maxAgeInSeconds(31_536_000)))
            .addFilterBefore(new RateLimitFilter(limiter, props.security().authRequestsPerMinutePerIp(), mapper),
                CsrfFilter.class)
            .addFilterBefore(new AuthDiagnosticsFilter(), RateLimitFilter.class) // one safe log line per sign-in request
            .addFilterAfter(new CsrfCookieFilter(), CsrfFilter.class) // XSRF-TOKEN cookie on every response
            .addFilterAfter(new MustChangePasswordFilter(mapper), CsrfCookieFilter.class);

        return http.build();
    }

    private CorsConfigurationSource corsSource(AppProperties props) {
        List<String> origins = props.security().allowedOrigins();
        if (origins == null || origins.isEmpty() || origins.stream().anyMatch(o -> o.contains("*"))) {
            throw new IllegalStateException("CORS_ALLOWED_ORIGINS must list explicit origins (no wildcards)");
        }
        CorsConfiguration cfg = new CorsConfiguration();
        cfg.setAllowedOrigins(origins);
        cfg.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cfg.setAllowedHeaders(List.of("Content-Type", "X-XSRF-TOKEN", "Accept"));
        cfg.setAllowCredentials(true);
        cfg.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", cfg);
        return source;
    }
}
