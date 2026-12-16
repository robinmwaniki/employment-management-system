package com.ems.config;

import com.ems.security.filter.JwtAuthenticationFilter;
import com.ems.security.handler.ApiSecurityErrorHandler;
import com.ems.security.jwt.JwtService;
import com.ems.security.service.CustomUserDetailsService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.web.cors.CorsConfigurationSource;

/** API-only security. React is the only UI; non-API routes are denied. */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {
    private static final String ADMIN = "ADMIN";
    private static final String HR_MANAGER = "HR_MANAGER";

    private final CorsConfigurationSource corsConfigurationSource;
    private final CustomUserDetailsService userDetailsService;
    private final JwtService jwtService;
    private final ApiSecurityErrorHandler apiSecurityErrorHandler;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public AuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration)
            throws Exception {
        return configuration.getAuthenticationManager();
    }

    /** Demo exposes only explicitly permitted synthetic API operations. */
    @Bean
    @Order(1)
    @Profile("demo")
    public SecurityFilterChain demoApiFilterChain(HttpSecurity http) throws Exception {
        http
                .securityMatcher("/**")
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint(apiSecurityErrorHandler)
                        .accessDeniedHandler(apiSecurityErrorHandler))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/api/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/demo/login").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/auth/me", "/api/me/**").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/departments", "/api/departments/**")
                        .hasAnyRole(ADMIN, HR_MANAGER, "EMPLOYEE")
                        .requestMatchers(HttpMethod.GET, "/api/announcements/public/**")
                        .hasAnyRole(ADMIN, HR_MANAGER, "EMPLOYEE")
                        .requestMatchers(HttpMethod.GET, "/api/**").hasAnyRole(ADMIN, HR_MANAGER)
                        .anyRequest().denyAll())
                .authenticationProvider(authenticationProvider())
                .addFilterBefore(new JwtAuthenticationFilter(jwtService, userDetailsService),
                        UsernamePasswordAuthenticationFilter.class)
                .headers(headers -> headers.referrerPolicy(referrer -> referrer.policy(
                        ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN)));
        return http.build();
    }

    /** Main backend is API-only, stateless and deny-by-default outside its REST surface. */
    @Bean
    @Order(1)
    @Profile("!demo")
    public SecurityFilterChain apiOnlyFilterChain(HttpSecurity http) throws Exception {
        http
                .securityMatcher("/**")
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint(apiSecurityErrorHandler)
                        .accessDeniedHandler(apiSecurityErrorHandler))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/api/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                        .requestMatchers("/v3/api-docs", "/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**")
                        .hasRole(ADMIN)
                        .requestMatchers("/api/auth/register").authenticated()
                        .requestMatchers("/api/auth/me", "/api/auth/change-password", "/api/me/**").authenticated()
                        .requestMatchers("/api/departments", "/api/departments/**").authenticated()
                        .requestMatchers("/api/access/**").authenticated()
                        // These APIs use domain permissions at the controller boundary.
                        // Do not impose legacy role checks before method security evaluates them.
                        .requestMatchers(
                                "/api/users/**",
                                "/api/company-profile/**",
                                "/api/reports/**",
                                "/api/dashboard/**",
                                "/api/notifications/**",
                                "/api/payslips/**",
                                "/api/system-logs/**",
                                "/api/attendance/**",
                                "/api/leaves/**",
                                "/api/payroll/**",
                                "/api/employees/**",
                                "/api/performance/**",
                                "/api/announcements/**"
                        ).authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/announcements/public/**")
                        .hasAnyRole(ADMIN, HR_MANAGER, "EMPLOYEE")
                        .requestMatchers("/api/**").hasAnyRole(ADMIN, HR_MANAGER)
                        .anyRequest().denyAll())
                .authenticationProvider(authenticationProvider())
                .addFilterBefore(new JwtAuthenticationFilter(jwtService, userDetailsService),
                        UsernamePasswordAuthenticationFilter.class)
                .headers(headers -> headers.referrerPolicy(referrer -> referrer.policy(
                        ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN)));
        return http.build();
    }
}
