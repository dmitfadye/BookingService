package com.example.booking.config;

import com.example.booking.controller.ApiError;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

/**
 * Конфигурация Spring Security для лабораторной работы №4.
 *
 * <p>Схема для демонстрации ролей: HTTP Basic, stateless, пользователи в памяти.
 * Два независимых хранилища credentials: in-memory демо-пользователи и база
 * данных ({@link DbUserDetailsService} поверх {@code app_users}, логин — e-mail).
 * Аутентификация идёт по цепочке провайдеров: сначала память, затем база.</p>
 *
 * <p>Саморегистрация ({@code POST /api/users/register}) открыта и всегда создаёт
 * CUSTOMER (роли в запросе нет); создание пользователей с произвольной ролью
 * через {@code POST /api/users} — только ADMIN.
 * Пространства создают ADMIN и MANAGER, удаляют — только ADMIN.
 * Бронирования читают и создают все роли, удаляют — только ADMIN.</p>
 *
 * <p>Демо-учётки in-memory (логин / пароль / роли):<br>
 * admin / admin123 — ADMIN;<br>
 * manager / manager123 — MANAGER;<br>
 * customer / customer123 — CUSTOMER.<br>
 * Зарегистрированные через API входят по своему e-mail и паролю.</p>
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
     * Строит менеджер аутентификации из двух провайдеров с общим BCrypt-encoder:
     * сначала in-memory демо-пользователи, затем база данных.
     *
     * <p>{@code ProviderManager} перебирает провайдеры по порядку: если первый
     * не знает логин ({@code UsernameNotFoundException} → неверные credentials),
     * запрос уходит второму. Явный бин вместо авто-конфигурации, чтобы порядок
     * и состав цепочки не зависели от магии Boot.</p>
     *
     * @param encoder encoder для сверки паролей
     * @param inMemory in-memory пользователи
     * @param dbUsers пользователи базы данных
     * @return менеджер аутентификации
     */
    @Bean
    public AuthenticationManager authenticationManager(PasswordEncoder encoder,
                                                       InMemoryUserDetailsManager inMemory,
                                                       DbUserDetailsService dbUsers) {
        DaoAuthenticationProvider memoryProvider = passwordCheckingProvider(
                encoder, inMemory, "in-memory");
        DaoAuthenticationProvider dbProvider = passwordCheckingProvider(
                encoder, dbUsers, "database");
        log.info("Security: цепочка аутентификации: in-memory -> database");
        return new ProviderManager(memoryProvider, dbProvider);
    }

    private static DaoAuthenticationProvider passwordCheckingProvider(
            PasswordEncoder encoder, UserDetailsService users, String storeName) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(users);
        provider.setPasswordEncoder(encoder);
        provider.setHideUserNotFoundExceptions(false);
        log.info("Security: провайдер аутентификации '{}' готов", storeName);
        return provider;
    }

    /**
     * Настраивает цепочку фильтров: Basic-auth, без сессий и CSRF, доступ по ролям.
     *
     * @param http конфигуратор
     * @param authenticationManager цепочка провайдеров in-memory + database
     * @return цепочка фильтров
     * @throws Exception при ошибке конфигурации
     */
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http,
                                           AuthenticationManager authenticationManager,
                                           AuthenticationEntryPoint authenticationEntryPoint,
                                           AccessDeniedHandler accessDeniedHandler) throws Exception {
        http.csrf(csrf -> csrf.disable());
        http.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        // Точку входа задаём и здесь: BasicAuthenticationFilter хранит свою копию
        // и иначе отвечает пустым 401 без JSON и лога при неверном пароле.
        http.httpBasic(basic -> basic.authenticationEntryPoint(authenticationEntryPoint));
        http.authenticationManager(authenticationManager);
        http.exceptionHandling(exceptions -> exceptions
                .authenticationEntryPoint(authenticationEntryPoint)
                .accessDeniedHandler(accessDeniedHandler));
        http.authorizeHttpRequests(auth -> auth
                .requestMatchers(
                        "/swagger-ui.html",
                        "/swagger-ui/**",
                        "/v3/api-docs",
                        "/v3/api-docs/**",
                        "/swagger-resources/**",
                        "/webjars/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/users/register").permitAll()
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

    /**
     * Возвращает JSON с текстом ошибки и пишет в лог каждый неаутентифицированный
     * запрос (по умолчанию Spring отвечает пустым 401 молча).
     *
     * @param objectMapper маппер для тела ответа
     * @return точка входа при отсутствии аутентификации
     */
    @Bean
    public AuthenticationEntryPoint authenticationEntryPoint(ObjectMapper objectMapper) {
        return (request, response, exception) -> {
            log.warn("Неаутентифицированный запрос: {} {}", request.getMethod(), request.getRequestURI());
            writeError(response, objectMapper, HttpStatus.UNAUTHORIZED, "Требуется аутентификация");
        };
    }

    /**
     * Возвращает JSON с текстом ошибки и пишет в лог каждый отказ по ролям
     * на уровне URL-фильтров (по умолчанию Spring отвечает пустым 403 молча).
     *
     * @param objectMapper маппер для тела ответа
     * @return обработчик отказа в доступе
     */
    @Bean
    public AccessDeniedHandler accessDeniedHandler(ObjectMapper objectMapper) {
        return (request, response, exception) -> {
            String username = request.getUserPrincipal() != null
                    ? request.getUserPrincipal().getName()
                    : "anonymous";
            log.warn("Доступ запрещён для '{}': {} {}", username, request.getMethod(), request.getRequestURI());
            writeError(response, objectMapper, HttpStatus.FORBIDDEN, "Доступ запрещён: недостаточно прав");
        };
    }

    private static void writeError(HttpServletResponse response, ObjectMapper objectMapper,
                                   HttpStatus status, String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getWriter(), new ApiError(Instant.now(), message));
    }
}
