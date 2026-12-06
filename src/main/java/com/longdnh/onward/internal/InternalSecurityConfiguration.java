package com.longdnh.onward.internal;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;

import com.longdnh.onward.common.Exception.ApiErrorWriter;
import com.longdnh.onward.common.constants.ApiErrorCodes;
import com.longdnh.onward.common.constants.ApiPaths;
import com.longdnh.onward.common.constants.ClientMessages;

import lombok.extern.slf4j.Slf4j;

/**
 * A separate filter chain for /internal/**, ordered before the user-facing chain so that it is the one
 * matched. No CSRF (no cookies are involved), no JWT: only the internal token. A user token on these routes
 * is simply ignored, so a leaked user credential never reaches the snapshot.
 */
@Slf4j
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(InternalProperties.class)
public class InternalSecurityConfiguration {

    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE + 100)
    public SecurityFilterChain internalSecurityFilterChain(HttpSecurity http, InternalProperties properties,
                                                           ApiErrorWriter errorWriter) throws Exception {
        if (!properties.isConfigured()) {
            log.warn("app.internal.token is not set: every request to {} will be rejected", ApiPaths.Internal.PATTERN);
        }
        return http.securityMatcher(ApiPaths.Internal.PATTERN)
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .addFilterBefore(new InternalTokenFilter(properties), AuthorizationFilter.class)
                .authorizeHttpRequests(authorize -> authorize.anyRequest().hasRole("INTERNAL_SERVICE"))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, exception) -> errorWriter.write(
                                response, 401, ApiErrorCodes.UNAUTHENTICATED, ClientMessages.AUTHENTICATION_REQUIRED))
                        .accessDeniedHandler((request, response, exception) -> errorWriter.write(
                                response, 403, ApiErrorCodes.FORBIDDEN, ClientMessages.ACCESS_DENIED)))
                .build();
    }
}
