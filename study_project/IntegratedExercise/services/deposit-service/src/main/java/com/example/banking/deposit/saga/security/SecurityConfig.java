package com.example.banking.deposit.saga.security;

import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {


    @Bean
    //Spring Security 的基础设施会收集 SecurityFilterChain 类型的 Bean，再由 Spring Boot 把安全入口注册到 Servlet 容器中
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http.csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests((authroize -> authroize
                                .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                                .requestMatchers("/actuator/health").permitAll()
                                .requestMatchers("/api/**").authenticated()
                                .anyRequest().denyAll()
                        )
                ).oauth2ResourceServer(
                        resourceServcer -> resourceServcer.jwt(Customizer.withDefaults()));
        return http.build();
    }
}
