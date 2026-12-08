package com.uniflow.academicservice.security.config;

import com.uniflow.academicservice.security.filter.JwtAuthorizationFilter;
import lombok.AllArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableMethodSecurity
@AllArgsConstructor
public class SecurityFilterChainConfig {
    private final JwtAuthorizationFilter jwtAuthorizationFilter;
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity httpSecurity) throws Exception {
        httpSecurity.authorizeHttpRequests(auth -> auth
                        .requestMatchers("/faculty/create", "/faculty/delete/**", "/faculty/admin/get/**", "/faculty/exists/**",
                                "/specialization/create", "/specialization/delete/**", "/specialization/admin/get/**",
                                "/specialization/validate", "/specialization/validate/faculty-specialization",
                                "/subject/create", "/subject/delete/**", "/subject/validate").hasRole("ADMIN")
                        .requestMatchers("/faculty/internal/get/name/**", "/specialization/internal/get/name/**").hasAnyRole("ADMIN", "STUDENT")
                        .requestMatchers("/subject/available").hasRole("STUDENT")
                        .anyRequest().authenticated()).csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(jwtAuthorizationFilter, UsernamePasswordAuthenticationFilter.class);
        return httpSecurity.build();
    }
}