package com.trainreservation;

import com.trainreservation.repository.PassengerRepository;
import com.trainreservation.repository.ReservationRepository;
import com.trainreservation.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class EndToEndFlowTest {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final Instant FIXED_NOW = ZonedDateTime.of(2026, 12, 28, 10, 0, 0, 0, IST).toInstant();
    private static final Pattern FORM_TOKEN_PATTERN = Pattern.compile("name=\"formToken\" value=\"([^\"]+)\"");

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ReservationRepository reservationRepository;

    @Autowired
    private PassengerRepository passengerRepository;

    @MockitoBean
    private Clock clock;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        when(clock.getZone()).thenReturn(IST);
        when(clock.instant()).thenReturn(FIXED_NOW);

        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();

        passengerRepository.deleteAll();
        reservationRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void fullUserJourneyRegisterLoginBookListCancelLogout() throws Exception {
        // 1. Register
        mockMvc.perform(get("/register"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("fullName", "Irfan Khan")
                        .param("loginId", "irfan.e2e")
                        .param("password", "Secret123")
                        .param("confirmPassword", "Secret123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        // 2. Login (case-insensitive)
        MvcResult loginResult = mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("loginId", "IRFAN.E2E")
                        .param("password", "Secret123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"))
                .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);

        mockMvc.perform(get("/").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Irfan Khan")));

        // 3. Train lookup
        mockMvc.perform(get("/api/trains/12951").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trainName").value("Mumbai Rajdhani Express"));

        // 4. Book ticket
        MvcResult formResult = mockMvc.perform(get("/reservations/new").session(session))
                .andExpect(status().isOk())
                .andReturn();
        Matcher matcher = FORM_TOKEN_PATTERN.matcher(formResult.getResponse().getContentAsString());
        assertThat(matcher.find()).isTrue();
        String formToken = matcher.group(1);

        MvcResult bookResult = mockMvc.perform(post("/reservations")
                        .session(session)
                        .with(csrf())
                        .param("formToken", formToken)
                        .param("trainNumber", "12951")
                        .param("sourceCode", "MMCT")
                        .param("destinationCode", "NDLS")
                        .param("classType", "3A")
                        .param("journeyDate", "2026-12-29")
                        .param("passengers[0].name", "Irfan Khan")
                        .param("passengers[0].age", "22")
                        .param("passengers[0].gender", "Male")
                        .param("passengers[1].name", "Zoya Khan")
                        .param("passengers[1].age", "20")
                        .param("passengers[1].gender", "Female"))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        String redirectUrl = bookResult.getResponse().getRedirectedUrl();
        assertThat(redirectUrl).startsWith("/reservations/");
        String pnr = redirectUrl.substring("/reservations/".length());
        assertThat(pnr).matches("^\\d{10}$");

        mockMvc.perform(get(redirectUrl).session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(pnr)))
                .andExpect(content().string(containsString("Zoya Khan")))
                .andExpect(content().string(containsString("BOOKED")));

        // 5. List bookings
        mockMvc.perform(get("/reservations").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(pnr)))
                .andExpect(content().string(containsString("12951")));

        // 6. Cancel booking
        mockMvc.perform(get("/cancel").param("pnr", pnr).session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(pnr)))
                .andExpect(content().string(containsString(">OK<")));

        mockMvc.perform(post("/cancel/" + pnr).session(session).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cancel?pnr=" + pnr));

        mockMvc.perform(get("/reservations").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("CANCELLED")));

        // 7. Logout and verify session invalidated
        mockMvc.perform(post("/logout").session(session).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?logout"));

        mockMvc.perform(get("/").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }
}
