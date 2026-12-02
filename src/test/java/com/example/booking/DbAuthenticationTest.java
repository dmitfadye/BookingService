package com.example.booking;

import com.example.booking.dto.CustomerRegistrationRequest;
import com.example.booking.dto.BookingRequest;
import com.example.booking.dto.UserRequest;
import com.example.booking.dto.WorkspaceRequest;
import com.example.booking.model.User;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Проверяет аутентификацию пользователей базы данных (лабораторная работа №4).
 *
 * <p>Зарегистрированный через API пользователь входит по своему e-mail и паролю:
 * сначала его ищут в in-memory хранилище, затем в базе через DbUserDetailsService.</p>
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:dbauth;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DbAuthenticationTest {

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
    void shouldAuthenticateRegisteredCustomerByEmail() throws Exception {
        registerCustomer("dbuser@mail.ru", "secret123");

        mockMvc.perform(get("/api/bookings")
                        .with(httpBasic("dbuser@mail.ru", "secret123")))
                .andExpect(status().isOk());
    }

    @Test
    void shouldAuthenticateManagerCreatedByAdmin() throws Exception {
        UserRequest manager = new UserRequest(
                "Смирнова Ольга Викторовна", "dbmanager@mail.ru", "manager123",
                UserRole.MANAGER, null, "Отдел бронирования", null, null);
        mockMvc.perform(post("/api/users")
                        .with(httpBasic("admin", "admin123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(manager)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("MANAGER"));

        mockMvc.perform(get("/api/workspaces")
                        .with(httpBasic("dbmanager@mail.ru", "manager123")))
                .andExpect(status().isOk());
    }

    @Test
    void shouldRejectWrongPassword() throws Exception {
        registerCustomer("wrongpass@mail.ru", "secret123");

        mockMvc.perform(get("/api/bookings")
                        .with(httpBasic("wrongpass@mail.ru", "other")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Требуется аутентификация"));
    }

    @Test
    void shouldRejectDeactivatedUser() throws Exception {
        registerCustomer("inactive@mail.ru", "secret123");
        User user = userJpaRepository.findByEmailIgnoreCase("inactive@mail.ru").orElseThrow();
        user.deactivate();
        userJpaRepository.save(user);

        mockMvc.perform(get("/api/bookings")
                        .with(httpBasic("inactive@mail.ru", "secret123")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldKeepInMemoryUsersWorking() throws Exception {
        mockMvc.perform(get("/api/bookings")
                        .with(httpBasic("admin", "admin123")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/bookings")
                        .with(httpBasic("customer", "customer123")))
                .andExpect(status().isOk());
    }

    @Test
    void shouldScopeBookingsToOwner() throws Exception {
        registerCustomer("ownera@mail.ru", "secret123");
        registerCustomer("ownerb@mail.ru", "secret123");
        long workspaceId = createWorkspaceAsAdmin();
        long bookingA = createBooking("ownera@mail.ru", "secret123", workspaceId, 10);
        long bookingB = createBooking("ownerb@mail.ru", "secret123", workspaceId, 14);

        MvcResult own = mockMvc.perform(get("/api/bookings")
                        .with(httpBasic("ownera@mail.ru", "secret123")))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode ownList = objectMapper.readTree(
                own.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(ownList.size()).isEqualTo(1);
        assertThat(ownList.get(0).get("id").asLong()).isEqualTo(bookingA);

        mockMvc.perform(get("/api/bookings/" + bookingB)
                        .with(httpBasic("ownera@mail.ru", "secret123")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/bookings/" + bookingB)
                        .with(httpBasic("admin", "admin123")))
                .andExpect(status().isOk());
    }

    @Test
    void shouldForceCustomerIdToOwn() throws Exception {
        registerCustomer("forceda@mail.ru", "secret123");
        long victimId = registerAndGetId("victim@mail.ru");
        long workspaceId = createWorkspaceAsAdmin();
        LocalDateTime start = LocalDateTime.now().plusDays(10).withHour(10).withMinute(0).withSecond(0).withNano(0);
        BookingRequest someoneElses = new BookingRequest(victimId, workspaceId, start, start.plusHours(2));
        MvcResult result = mockMvc.perform(post("/api/bookings")
                        .with(httpBasic("forceda@mail.ru", "secret123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(someoneElses)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode body = objectMapper.readTree(
                result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(body.get("customerEmail").asText()).isEqualTo("forceda@mail.ru");
    }

    @Test
    void shouldForbidManagingOthersBookings() throws Exception {
        registerCustomer("actora@mail.ru", "secret123");
        registerCustomer("targetb@mail.ru", "secret123");
        long workspaceId = createWorkspaceAsAdmin();
        long bookingB = createBooking("targetb@mail.ru", "secret123", workspaceId, 10);

        mockMvc.perform(post("/api/bookings/" + bookingB + "/cancel")
                        .with(httpBasic("actora@mail.ru", "secret123")))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/bookings/" + bookingB)
                        .with(httpBasic("actora@mail.ru", "secret123")))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/bookings/" + bookingB + "/cancel")
                        .with(httpBasic("admin", "admin123")))
                .andExpect(status().isOk());
    }

    @Test
    void shouldDenyBookingCreationWithoutDbRecord() throws Exception {
        registerCustomer("nodbvictim@mail.ru", "secret123");
        long victimId = userJpaRepository.findByEmailIgnoreCase("nodbvictim@mail.ru").orElseThrow().getId();
        long workspaceId = createWorkspaceAsAdmin();
        LocalDateTime start = LocalDateTime.now().plusDays(10).withHour(10).withMinute(0).withSecond(0).withNano(0);
        BookingRequest request = new BookingRequest(victimId, workspaceId, start, start.plusHours(2));
        mockMvc.perform(post("/api/bookings")
                        .with(httpBasic("customer", "customer123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    private void registerCustomer(String email, String password) throws Exception {
        CustomerRegistrationRequest request = new CustomerRegistrationRequest(
                "Петров Иван Сергеевич", email, password, "+7 900 111-22-33", "ООО Ромашка");
        MvcResult result = mockMvc.perform(post("/api/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode body = objectMapper.readTree(
                result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(body.get("role").asText()).isEqualTo("CUSTOMER");
    }

    private long registerAndGetId(String email) throws Exception {
        registerCustomer(email, "secret123");
        return userJpaRepository.findByEmailIgnoreCase(email).orElseThrow().getId();
    }

    private long createWorkspaceAsAdmin() throws Exception {
        WorkspaceRequest request =
                new WorkspaceRequest(
                        "Зал Тест", "3 этаж", 10, new BigDecimal("1000.00"),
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

    private long createBooking(String email, String password, long workspaceId, int hour) throws Exception {
        long customerId = userJpaRepository.findByEmailIgnoreCase(email).orElseThrow().getId();
        LocalDateTime start = LocalDateTime.now().plusDays(10)
                .withHour(hour).withMinute(0).withSecond(0).withNano(0);
        BookingRequest request = new BookingRequest(customerId, workspaceId, start, start.plusHours(2));
        MvcResult result = mockMvc.perform(post("/api/bookings")
                        .with(httpBasic(email, password))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(
                result.getResponse().getContentAsString(StandardCharsets.UTF_8)).get("id").asLong();
    }
}
