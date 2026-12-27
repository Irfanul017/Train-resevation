package com.trainreservation.controller;

import com.trainreservation.dto.BookingRequest;
import com.trainreservation.dto.PassengerRequest;
import com.trainreservation.dto.RegisterRequest;
import com.trainreservation.entity.Reservation;
import com.trainreservation.entity.ReservationStatus;
import com.trainreservation.repository.PassengerRepository;
import com.trainreservation.repository.ReservationRepository;
import com.trainreservation.repository.UserRepository;
import com.trainreservation.service.BookingService;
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
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class CancelControllerTest {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final Instant FIXED_NOW = ZonedDateTime.of(2026, 12, 28, 10, 0, 0, 0, IST).toInstant();

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserService userService;

    @Autowired
    private BookingService bookingService;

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

    private Reservation createBookingFor(String loginId, LocalDate journeyDate) {
        BookingRequest request = new BookingRequest();
        request.setTrainNumber("12951"); // departs MMCT at 17:00
        request.setSourceCode("MMCT");
        request.setDestinationCode("NDLS");
        request.setClassType("3A");
        request.setJourneyDate(journeyDate);
        request.setPassengers(List.of(new PassengerRequest("Test Passenger", 24, "Male")));
        return bookingService.createBooking(loginId, request);
    }

    @Test
    void unauthenticatedRequestsRedirectToLogin() throws Exception {
        mockMvc.perform(get("/cancel"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        mockMvc.perform(post("/cancel/1234567890").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void validBookingChangesToCancelledAndSecondCancellationIsRefused() throws Exception {
        Reservation booking = createBookingFor("irfan.khan", LocalDate.of(2026, 12, 29));
        MockHttpSession session = loginAs("irfan.khan");

        mockMvc.perform(get("/cancel").param("pnr", booking.getPnr()).session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(booking.getPnr())))
                .andExpect(content().string(containsString("Test Passenger")))
                .andExpect(content().string(containsString(">OK<")));

        mockMvc.perform(post("/cancel/" + booking.getPnr()).session(session).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cancel?pnr=" + booking.getPnr()))
                .andExpect(flash().attributeExists("successMessage"));

        Reservation updated = reservationRepository.findById(booking.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(updated.getCancelledAt()).isNotNull();

        // Second cancellation must be refused
        mockMvc.perform(post("/cancel/" + booking.getPnr()).session(session).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cancel?pnr=" + booking.getPnr()))
                .andExpect(flash().attributeExists("errorMessage"));
    }

    @Test
    void departedJourneyCancellationIsRefused() throws Exception {
        // 12951 departs MMCT at 17:00 on 2026-12-28
        Reservation booking = createBookingFor("irfan.khan", LocalDate.of(2026, 12, 28));
        MockHttpSession session = loginAs("irfan.khan");

        // Move clock to 17:05 on 2026-12-28 (after departure)
        when(clock.instant()).thenReturn(
                ZonedDateTime.of(2026, 12, 28, 17, 5, 0, 0, IST).toInstant()
        );

        mockMvc.perform(post("/cancel/" + booking.getPnr()).session(session).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cancel?pnr=" + booking.getPnr()))
                .andExpect(flash().attributeExists("errorMessage"));

        Reservation stillBooked = reservationRepository.findById(booking.getId()).orElseThrow();
        assertThat(stillBooked.getStatus()).isEqualTo(ReservationStatus.BOOKED);
    }

    @Test
    void unknownPnrOtherUsersPnrAndInvalidFormatAreHandled() throws Exception {
        Reservation otherBooking = createBookingFor("other.user", LocalDate.of(2026, 12, 29));
        MockHttpSession irfanSession = loginAs("irfan.khan");

        mockMvc.perform(get("/cancel").param("pnr", "12345").session(irfanSession))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("PNR must be exactly 10 digits")));

        mockMvc.perform(get("/cancel").param("pnr", "9999999999").session(irfanSession))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("No booking found")));

        mockMvc.perform(get("/cancel").param("pnr", otherBooking.getPnr()).session(irfanSession))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("No booking found")));

        mockMvc.perform(post("/cancel/" + otherBooking.getPnr()).session(irfanSession).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("notFoundMessage", "No booking found"));

        Reservation unchanged = reservationRepository.findById(otherBooking.getId()).orElseThrow();
        assertThat(unchanged.getStatus()).isEqualTo(ReservationStatus.BOOKED);
    }
}
