package com.trainreservation.controller;

import com.trainreservation.dto.RegisterRequest;
import com.trainreservation.entity.Reservation;
import com.trainreservation.repository.PassengerRepository;
import com.trainreservation.repository.ReservationRepository;
import com.trainreservation.repository.UserRepository;
import com.trainreservation.service.UserService;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
class ReservationControllerTest {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final Instant FIXED_NOW = ZonedDateTime.of(2026, 12, 28, 10, 0, 0, 0, IST).toInstant();
    private static final Pattern FORM_TOKEN_PATTERN = Pattern.compile("name=\"formToken\" value=\"([^\"]+)\"");

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserService userService;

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

        registerUser("Irfan Khan", "irfan.khan");
        registerUser("Other User", "other.user");
    }

    private void registerUser(String fullName, String loginId) {
        RegisterRequest request = new RegisterRequest();
        request.setFullName(fullName);
        request.setLoginId(loginId);
        request.setPassword("Secret123");
        request.setConfirmPassword("Secret123");
        userService.register(request);
    }

    private MockHttpSession loginAs(String loginId) throws Exception {
        MvcResult result = mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("loginId", loginId)
                        .param("password", "Secret123"))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private String fetchFormToken(MockHttpSession session) throws Exception {
        MvcResult result = mockMvc.perform(get("/reservations/new").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(">Insert<")))
                .andReturn();
        Matcher matcher = FORM_TOKEN_PATTERN.matcher(result.getResponse().getContentAsString());
        assertThat(matcher.find()).isTrue();
        return matcher.group(1);
    }

    @Test
    void unauthenticatedGetNewRedirectsToLogin() throws Exception {
        mockMvc.perform(get("/reservations/new"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void validBookingShowsPnrAndAllPassengersAndOwnerCheckApplies() throws Exception {
        MockHttpSession session = loginAs("irfan.khan");
        String formToken = fetchFormToken(session);

        MvcResult postResult = mockMvc.perform(post("/reservations")
                        .session(session)
                        .with(csrf())
                        .param("formToken", formToken)
                        .param("trainNumber", "12951")
                        .param("sourceCode", "MMCT")
                        .param("destinationCode", "NDLS")
                        .param("classType", "3A")
                        .param("journeyDate", "2026-12-29")
                        .param("passengers[0].name", "Ayaan Khan")
                        .param("passengers[0].age", "28")
                        .param("passengers[0].gender", "Male")
                        .param("passengers[1].name", "Sara Khan")
                        .param("passengers[1].age", "25")
                        .param("passengers[1].gender", "Female"))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        Reservation saved = reservationRepository.findAll().get(0);
        assertThat(postResult.getResponse().getRedirectedUrl()).isEqualTo("/reservations/" + saved.getPnr());

        mockMvc.perform(get("/reservations/" + saved.getPnr()).session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(saved.getPnr())))
                .andExpect(content().string(containsString("Ayaan Khan")))
                .andExpect(content().string(containsString("Sara Khan")));

        MockHttpSession otherSession = loginAs("other.user");
        mockMvc.perform(get("/reservations/" + saved.getPnr()).session(otherSession))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("No booking found")));
    }

    @Test
    void submittingTwiceWithSameTokenCreatesOnlyOneBooking() throws Exception {
        MockHttpSession session = loginAs("irfan.khan");
        String formToken = fetchFormToken(session);

        mockMvc.perform(post("/reservations")
                        .session(session)
                        .with(csrf())
                        .param("formToken", formToken)
                        .param("trainNumber", "12951")
                        .param("sourceCode", "MMCT")
                        .param("destinationCode", "NDLS")
                        .param("classType", "2A")
                        .param("journeyDate", "2026-12-29")
                        .param("passengers[0].name", "Irfan Khan")
                        .param("passengers[0].age", "22")
                        .param("passengers[0].gender", "Male"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/reservations")
                        .session(session)
                        .with(csrf())
                        .param("formToken", formToken)
                        .param("trainNumber", "12951")
                        .param("sourceCode", "MMCT")
                        .param("destinationCode", "NDLS")
                        .param("classType", "2A")
                        .param("journeyDate", "2026-12-29")
                        .param("passengers[0].name", "Irfan Khan")
                        .param("passengers[0].age", "22")
                        .param("passengers[0].gender", "Male"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/reservations/new"));

        assertThat(reservationRepository.count()).isEqualTo(1);
    }

    @Test
    void invalidSubmissionShowsFieldErrorsAndKeepsEnteredValues() throws Exception {
        MockHttpSession session = loginAs("irfan.khan");
        String formToken = fetchFormToken(session);

        mockMvc.perform(post("/reservations")
                        .session(session)
                        .with(csrf())
                        .param("formToken", formToken)
                        .param("trainNumber", "12951")
                        .param("sourceCode", "NDLS")
                        .param("destinationCode", "MMCT")
                        .param("classType", "SL")
                        .param("journeyDate", "2026-12-29")
                        .param("passengers[0].name", "Irfan Khan")
                        .param("passengers[0].age", "22")
                        .param("passengers[0].gender", "Male"))
                .andExpect(status().isOk())
                .andExpect(view().name("reservations/new"))
                .andExpect(model().attributeHasFieldErrors("bookingRequest", "destinationCode"))
                .andExpect(content().string(containsString("Irfan Khan")))
                .andExpect(content().string(containsString("12951")));

        assertThat(reservationRepository.count()).isZero();
    }

    @Test
    void myBookingsListsOnlyOwnBookingsNewestFirstAndLinksToDetails() throws Exception {
        MockHttpSession irfanSession = loginAs("irfan.khan");
        MockHttpSession otherSession = loginAs("other.user");

        // Irfan creates two bookings (older 12951, newer 12002)
        String token1 = fetchFormToken(irfanSession);
        mockMvc.perform(post("/reservations")
                        .session(irfanSession)
                        .with(csrf())
                        .param("formToken", token1)
                        .param("trainNumber", "12951")
                        .param("sourceCode", "MMCT")
                        .param("destinationCode", "NDLS")
                        .param("classType", "3A")
                        .param("journeyDate", "2026-12-29")
                        .param("passengers[0].name", "Irfan First")
                        .param("passengers[0].age", "22")
                        .param("passengers[0].gender", "Male"))
                .andExpect(status().is3xxRedirection());

        when(clock.instant()).thenReturn(FIXED_NOW.plusSeconds(60));
        String token2 = fetchFormToken(irfanSession);
        mockMvc.perform(post("/reservations")
                        .session(irfanSession)
                        .with(csrf())
                        .param("formToken", token2)
                        .param("trainNumber", "12002")
                        .param("sourceCode", "NDLS")
                        .param("destinationCode", "RKMP")
                        .param("classType", "CC")
                        .param("journeyDate", "2026-12-30")
                        .param("passengers[0].name", "Irfan Second")
                        .param("passengers[0].age", "22")
                        .param("passengers[0].gender", "Male"))
                .andExpect(status().is3xxRedirection());

        // Other user creates one booking
        String otherToken = fetchFormToken(otherSession);
        mockMvc.perform(post("/reservations")
                        .session(otherSession)
                        .with(csrf())
                        .param("formToken", otherToken)
                        .param("trainNumber", "12627")
                        .param("sourceCode", "SBC")
                        .param("destinationCode", "NDLS")
                        .param("classType", "SL")
                        .param("journeyDate", "2026-12-30")
                        .param("passengers[0].name", "Other Passenger")
                        .param("passengers[0].age", "30")
                        .param("passengers[0].gender", "Female"))
                .andExpect(status().is3xxRedirection());

        var irfanUser = userRepository.findByLoginId("irfan.khan").orElseThrow();
        var otherUser = userRepository.findByLoginId("other.user").orElseThrow();
        var irfanBookings = reservationRepository.findByUserIdOrderByCreatedAtDescIdDesc(irfanUser.getId());
        var otherBooking = reservationRepository.findByUserIdOrderByCreatedAtDescIdDesc(otherUser.getId()).get(0);

        String listHtml = mockMvc.perform(get("/reservations").session(irfanSession))
                .andExpect(status().isOk())
                .andExpect(view().name("reservations/list"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        String newerPnr = irfanBookings.get(0).getPnr();
        String olderPnr = irfanBookings.get(1).getPnr();
        assertThat(listHtml).contains(newerPnr, olderPnr, "12002", "12951", "BOOKED");
        assertThat(listHtml).doesNotContain(otherBooking.getPnr());
        assertThat(listHtml).doesNotContain("12627");
        assertThat(listHtml.indexOf(newerPnr)).isLessThan(listHtml.indexOf(olderPnr));

        mockMvc.perform(get("/reservations/" + otherBooking.getPnr()).session(irfanSession))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("No booking found")));
    }
}
