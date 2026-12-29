package com.mailmind.backend.config;

import com.mailmind.backend.repository.UserRepository;
import com.mailmind.backend.security.JwtAuthenticationFilter;
import com.mailmind.backend.security.JwtService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import tools.jackson.databind.ObjectMapper;

@Configuration
public class SecurityConfig {

    @Bean
    public FilterRegistrationBean<JwtAuthenticationFilter> jwtFilterRegistration(
            JwtService jwtService,
            UserRepository userRepository,
            ObjectMapper objectMapper,
            @Value("${cors.allowed-origins:" + CorsConfig.DEFAULT_ALLOWED_ORIGINS + "}") String allowedOriginsCsv
    ) {
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(
                jwtService,
                userRepository,
                objectMapper,
                allowedOriginsCsv
        );
        FilterRegistrationBean<JwtAuthenticationFilter> registration = new FilterRegistrationBean<>();
        registration.setFilter(filter);
        registration.addUrlPatterns("/api/*");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 20);
        return registration;
    }
}
