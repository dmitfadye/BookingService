package com.example.booking.config;

import com.example.booking.model.User;
import com.example.booking.repository.UserJpaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Загружает пользователей из базы данных для Spring Security (лабораторная работа №4).
 *
 * <p>Логином служит e-mail из таблицы {@code app_users}, хеш пароля уже хранится
 * в BCrypt (тот же encoder, что и в {@link SecurityConfig}), роль
 * {@code UserRole} маппится в {@code ROLE_*}. Неактивные пользователи
 * помечаются {@code disabled} и не могут войти.</p>
 *
 * <p>Используется вторым провайдером в цепочке после in-memory демо-пользователей:
 * сначала проверяется память, затем база.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DbUserDetailsService implements UserDetailsService {

    private final UserJpaRepository userJpaRepository;

    /**
     * Загружает пользователя базы данных по e-mail.
     *
     * @param username e-mail пользователя (логин HTTP Basic)
     * @return данные для проверки пароля и ролей
     * @throws UsernameNotFoundException если e-mail нет в базе или пользователь деактивирован
     */
    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        User user = userJpaRepository.findByEmailIgnoreCase(username)
                .orElseThrow(() -> {
                    log.debug("Вход отклонён: e-mail {} нет в базе", username);
                    return new UsernameNotFoundException("Пользователь не найден: " + username);
                });
        if (!user.isActive()) {
            log.warn("Вход отклонён: пользователь {} деактивирован", username);
            throw new UsernameNotFoundException("Пользователь деактивирован: " + username);
        }
        log.debug("Вход пользователя базы данных: {} (роль {})", username, user.getRole());
        return org.springframework.security.core.userdetails.User.withUsername(user.getEmail())
                .password(user.getPasswordHash())
                .roles(user.getRole().name())
                .build();
    }
}
