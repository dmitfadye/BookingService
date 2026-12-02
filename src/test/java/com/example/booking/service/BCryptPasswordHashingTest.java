package com.example.booking.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Проверяет хеширование паролей штатным BCrypt-encoder из Spring Security,
 * который используется и сервисами, и конфигурацией безопасности (ЛР4).
 */
class BCryptPasswordHashingTest {

    private PasswordEncoder encoder;

    @BeforeEach
    void setUp() {
        encoder = new BCryptPasswordEncoder();
    }

    @Test
    void encodesPasswordAndDoesNotStoreItInPlainText() {
        String hash = encoder.encode("secret123");

        assertThat(hash).startsWith("$2a$");
        assertThat(hash).doesNotContain("secret123");
    }

    @Test
    void matchesCorrectPassword() {
        String hash = encoder.encode("secret123");

        assertThat(encoder.matches("secret123", hash)).isTrue();
    }

    @Test
    void rejectsWrongPassword() {
        String hash = encoder.encode("secret123");

        assertThat(encoder.matches("other", hash)).isFalse();
    }

    @Test
    void usesDifferentSaltForEachHash() {
        String first = encoder.encode("secret123");
        String second = encoder.encode("secret123");

        assertThat(first).isNotEqualTo(second);
        assertThat(encoder.matches("secret123", first)).isTrue();
        assertThat(encoder.matches("secret123", second)).isTrue();
    }
}
