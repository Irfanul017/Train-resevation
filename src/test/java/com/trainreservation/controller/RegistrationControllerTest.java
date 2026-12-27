package com.trainreservation.controller;

import com.trainreservation.entity.User;
import com.trainreservation.repository.PassengerRepository;
import com.trainreservation.repository.ReservationRepository;
import com.trainreservation.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
class RegistrationControllerTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ReservationRepository reservationRepository;

    @Autowired
    private PassengerRepository passengerRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();
        passengerRepository.deleteAll();
        reservationRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void getRegisterReturnsForm() throws Exception {
        mockMvc.perform(get("/register"))
                .andExpect(status().isOk())
                .andExpect(view().name("register"))
                .andExpect(model().attributeExists("registerRequest"));
    }

    @Test
    void validRegistrationSavesLowercaseUserWithBcryptHashAndRedirectsToLogin() throws Exception {
        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("fullName", "Irfan Khan")
                        .param("loginId", "Irfan.Khan")
                        .param("password", "Secret123")
                        .param("confirmPassword", "Secret123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"))
                .andExpect(flash().attributeExists("successMessage"));

        Optional<User> saved = userRepository.findByLoginId("irfan.khan");
        assertThat(saved).isPresent();
        assertThat(saved.get().getFullName()).isEqualTo("Irfan Khan");
        assertThat(saved.get().getPasswordHash()).isNotEqualTo("Secret123");
        assertThat(passwordEncoder.matches("Secret123", saved.get().getPasswordHash())).isTrue();
    }

    @Test
    void duplicateLoginIdInDifferentCaseIsRejected() throws Exception {
        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("fullName", "Alice One")
                        .param("loginId", "alice.user")
                        .param("password", "Secret123")
                        .param("confirmPassword", "Secret123"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("fullName", "Alice Two")
                        .param("loginId", "ALICE.USER")
                        .param("password", "Secret123")
                        .param("confirmPassword", "Secret123"))
                .andExpect(status().isOk())
                .andExpect(view().name("register"))
                .andExpect(model().attributeHasFieldErrors("registerRequest", "loginId"));

        assertThat(userRepository.count()).isEqualTo(1);
    }

    @Test
    void shortPasswordIsRejected() throws Exception {
        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("fullName", "Bob")
                        .param("loginId", "bob")
                        .param("password", "short")
                        .param("confirmPassword", "short"))
                .andExpect(status().isOk())
                .andExpect(view().name("register"))
                .andExpect(model().attributeHasFieldErrors("registerRequest", "password"));

        assertThat(userRepository.count()).isZero();
    }

    @Test
    void passwordExceeding72BytesIsRejected() throws Exception {
        String tooLong = "a".repeat(73);
        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("fullName", "Bob")
                        .param("loginId", "bob72")
                        .param("password", tooLong)
                        .param("confirmPassword", tooLong))
                .andExpect(status().isOk())
                .andExpect(view().name("register"))
                .andExpect(model().attributeHasFieldErrors("registerRequest", "password"));

        assertThat(userRepository.count()).isZero();
    }

    @Test
    void passwordMismatchIsRejected() throws Exception {
        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("fullName", "Bob")
                        .param("loginId", "bobmismatch")
                        .param("password", "Secret123")
                        .param("confirmPassword", "Different123"))
                .andExpect(status().isOk())
                .andExpect(view().name("register"))
                .andExpect(model().attributeHasFieldErrors("registerRequest", "confirmPassword"));

        assertThat(userRepository.count()).isZero();
    }

    @Test
    void nonLetterFullNameIsRejected() throws Exception {
        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("fullName", "Irfan123")
                        .param("loginId", "irfan123")
                        .param("password", "Secret123")
                        .param("confirmPassword", "Secret123"))
                .andExpect(status().isOk())
                .andExpect(view().name("register"))
                .andExpect(model().attributeHasFieldErrors("registerRequest", "fullName"));

        assertThat(userRepository.count()).isZero();
    }
}
