package com.example.booking.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Конфигурация Spring Security для лабораторной работы №4.
 *
 * <p>Схема для демонстрации ролей: HTTP Basic, stateless, пользователи в памяти.
 * Регистрация ({@code POST /api/users}) открыта, чтобы можно было создать первого
 * пользователя без токена; остальное управление пользователями — только ADMIN.
 * Пространства создают ADMIN и MANAGER, удаляют — только ADMIN.
 * Бронирования читают и создают все роли, удаляют — только ADMIN.</p>
 *
 * <p>Демо-учётки (логин / пароль / роли):<br>
 * admin / admin123 — ADMIN;<br>
 * manager / manager123 — MANAGER;<br>
 * customer / customer123 — CUSTOMER.</p>
 */
@Slf4j
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    /**
     * Создаёт BCrypt-encoder для хеширования паролей демо-пользователей.
     *
     * @return encoder
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * Создаёт трёх демо-пользователей в памяти по одному на роль.
     *
     * @param encoder encoder для паролей
     * @return менеджер пользователей
     */
    @Bean
    public InMemoryUserDetailsManager userDetailsService(PasswordEncoder encoder) {
        UserDetails admin = User.withUsername("admin")
                .password(encoder.encode("admin123"))
                .roles("ADMIN")
                .build();
        UserDetails manager = User.withUsername("manager")
                .password(encoder.encode("manager123"))
                .roles("MANAGER")
                .build();
        UserDetails customer = User.withUsername("customer")
                .password(encoder.encode("customer123"))
                .roles("CUSTOMER")
                .build();
        log.info("Security: инициализированы демо-пользователи admin(ADMIN), manager(MANAGER), customer(CUSTOMER)");
        return new InMemoryUserDetailsManager(admin, manager, customer);
    }

    /**
     * Настраивает цепочку фильтров: Basic-auth, без сессий и CSRF, доступ по ролям.
     *
     * @param http конфигуратор
     * @return цепочка фильтров
     * @throws Exception при ошибке конфигурации
     */
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http.csrf(csrf -> csrf.disable());
        http.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        http.httpBasic(Customizer.withDefaults());
        http.authorizeHttpRequests(auth -> auth
                .requestMatchers(
                        "/swagger-ui.html",
                        "/swagger-ui/**",
                        "/v3/api-docs",
                        "/v3/api-docs/**",
                        "/swagger-resources/**",
                        "/webjars/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/users").permitAll()
                .requestMatchers("/api/users/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/workspaces", "/api/workspaces/**")
                .hasAnyRole("ADMIN", "MANAGER", "CUSTOMER")
                .requestMatchers(HttpMethod.POST, "/api/workspaces", "/api/workspaces/**")
                .hasAnyRole("ADMIN", "MANAGER")
                .requestMatchers(HttpMethod.PUT, "/api/workspaces/**")
                .hasAnyRole("ADMIN", "MANAGER")
                .requestMatchers(HttpMethod.DELETE, "/api/workspaces/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/bookings", "/api/bookings/**")
                .hasAnyRole("ADMIN", "MANAGER", "CUSTOMER")
                .requestMatchers(HttpMethod.POST, "/api/bookings", "/api/bookings/**")
                .hasAnyRole("ADMIN", "MANAGER", "CUSTOMER")
                .requestMatchers(HttpMethod.PUT, "/api/bookings/**")
                .hasAnyRole("ADMIN", "MANAGER", "CUSTOMER")
                .requestMatchers(HttpMethod.DELETE, "/api/bookings/**").hasRole("ADMIN")
                .anyRequest().authenticated());
        return http.build();
    }
}
