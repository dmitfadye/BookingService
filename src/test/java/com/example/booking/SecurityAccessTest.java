package com.example.booking;

import com.example.booking.dto.BookingRequest;
import com.example.booking.dto.CustomerRegistrationRequest;
import com.example.booking.dto.UserRequest;
import com.example.booking.dto.WorkspaceRequest;
import com.example.booking.model.UserRole;
import com.example.booking.model.WorkspaceType;
import com.example.booking.repository.BookingJpaRepository;
import com.example.booking.repository.UserJpaRepository;
import com.example.booking.repository.WorkspaceJpaRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;

/**
 * Проверяет Spring Security из лабораторной работы №4.
 *
 * <p>401 для анонимов, 403 при нехватке роли, доступ по матрице:
 * пользователи — только ADMIN, удаление — только ADMIN,
 * создание пространств — ADMIN и MANAGER.</p>
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:security;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityAccessTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserJpaRepository userJpaRepository;

    @Autowired
    private WorkspaceJpaRepository workspaceJpaRepository;

    @Autowired
    private BookingJpaRepository bookingJpaRepository;

    @BeforeEach
    void cleanDatabase() {
        bookingJpaRepository.deleteAll();
        workspaceJpaRepository.deleteAll();
        userJpaRepository.deleteAll();
    }

    @Test
    void shouldDenyAnonymousAccessToBookings() throws Exception {
        mockMvc.perform(get("/api/bookings"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.message").value("Требуется аутентификация"));
        mockMvc.perform(get("/api/workspaces"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Требуется аутентификация"));
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldReturnJsonErrorForForbiddenAccess() throws Exception {
        mockMvc.perform(delete("/api/workspaces/1")
                        .with(httpBasic("customer", "customer123")))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.message").value("Доступ запрещён: недостаточно прав"));
    }

    @Test
    void shouldReturnJsonErrorForMalformedJsonAndUnknownPath() throws Exception {
        mockMvc.perform(post("/api/bookings")
                        .with(httpBasic("admin", "admin123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{not valid json}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").isNotEmpty());
        mockMvc.perform(get("/api/no-such-path")
                        .with(httpBasic("admin", "admin123")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void shouldAllowOpenRegistrationWithoutAuth() throws Exception {
        CustomerRegistrationRequest request = new CustomerRegistrationRequest(
                "Петров Иван Сергеевич", "new@mail.ru", "secret123",
                "+7 900 111-22-33", "ООО Ромашка");
        MvcResult result = mockMvc.perform(post("/api/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode body = objectMapper.readTree(
                result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(body.get("email").asText()).isEqualTo("new@mail.ru");
        assertThat(body.get("role").asText()).isEqualTo("CUSTOMER");
    }

    @Test
    void shouldPreventPrivilegeEscalationThroughRegistration() throws Exception {
        UserRequest adminRequest = new UserRequest(
                "Злоумышленник Хакер Хакерович", "evil@mail.ru", "secret123",
                UserRole.ADMIN, "Директор", null, null, null);
        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(adminRequest)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/users")
                        .with(httpBasic("customer", "customer123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(adminRequest)))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldAllowAdminToCreateAdmin() throws Exception {
        UserRequest adminRequest = new UserRequest(
                "Иванов Алексей Петрович", "boss@mail.ru", "admin123",
                UserRole.ADMIN, "Системный администратор", null, null, null);
        MvcResult result = mockMvc.perform(post("/api/users")
                        .with(httpBasic("admin", "admin123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(adminRequest)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode body = objectMapper.readTree(
                result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(body.get("role").asText()).isEqualTo("ADMIN");
    }

    @Test
    void shouldRestrictUsersListToAdmin() throws Exception {
        mockMvc.perform(get("/api/users")
                        .with(httpBasic("customer", "customer123")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/users")
                        .with(httpBasic("manager", "manager123")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/users")
                        .with(httpBasic("admin", "admin123")))
                .andExpect(status().isOk());
    }

    @Test
    void shouldAllowWorkspaceCreationForManagerButNotCustomer() throws Exception {
        WorkspaceRequest request = new WorkspaceRequest(
                "Зал Тест", "3 этаж", 10, new BigDecimal("1000.00"),
                WorkspaceType.MEETING_ROOM, true, false, null, null);
        mockMvc.perform(post("/api/workspaces")
                        .with(httpBasic("customer", "customer123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/workspaces")
                        .with(httpBasic("manager", "manager123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());
    }

    @Test
    void shouldAllowWorkspaceDeleteOnlyForAdmin() throws Exception {
        long workspaceId = createWorkspaceAsAdmin();
        mockMvc.perform(delete("/api/workspaces/" + workspaceId)
                        .with(httpBasic("manager", "manager123")))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/workspaces/" + workspaceId)
                        .with(httpBasic("customer", "customer123")))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/workspaces/" + workspaceId)
                        .with(httpBasic("admin", "admin123")))
                .andExpect(status().isNoContent());
    }

    @Test
    void shouldAllowBookingDeleteOnlyForAdmin() throws Exception {
        long customerId = createCustomerViaApi("booker@mail.ru");
        long workspaceId = createWorkspaceAsAdmin();
        LocalDateTime start = LocalDateTime.now().plusDays(10).withHour(10).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime end = start.plusHours(2);
        BookingRequest bookingRequest = new BookingRequest(customerId, workspaceId, start, end);
        MvcResult created = mockMvc.perform(post("/api/bookings")
                        .with(httpBasic("booker@mail.ru", "secret123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(bookingRequest)))
                .andExpect(status().isCreated())
                .andReturn();
        long bookingId = objectMapper.readTree(
                created.getResponse().getContentAsString(StandardCharsets.UTF_8)).get("id").asLong();

        mockMvc.perform(delete("/api/bookings/" + bookingId)
                        .with(httpBasic("customer", "customer123")))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/bookings/" + bookingId)
                        .with(httpBasic("admin", "admin123")))
                .andExpect(status().isNoContent());
    }

    @Test
    void shouldExposeSwaggerWithoutAuth() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk());
    }

    private long createWorkspaceAsAdmin() throws Exception {
        WorkspaceRequest request = new WorkspaceRequest(
                "Зал Альфа", "3 этаж", 10, new BigDecimal("1000.00"),
                WorkspaceType.MEETING_ROOM, true, false, null, null);
        MvcResult result = mockMvc.perform(post("/api/workspaces")
                        .with(httpBasic("admin", "admin123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(
                result.getResponse().getContentAsString(StandardCharsets.UTF_8)).get("id").asLong();
    }

    private long createCustomerViaApi(String email) throws Exception {
        CustomerRegistrationRequest request = new CustomerRegistrationRequest(
                "Петров Иван Сергеевич", email, "secret123",
                "+7 900 111-22-33", "ООО Ромашка");
        MvcResult result = mockMvc.perform(post("/api/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(
                result.getResponse().getContentAsString(StandardCharsets.UTF_8)).get("id").asLong();
    }
}
