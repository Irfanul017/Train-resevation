package com.trainreservation.service;

import com.trainreservation.dto.BookingRequest;
import com.trainreservation.dto.PassengerRequest;
import com.trainreservation.dto.RegisterRequest;
import com.trainreservation.entity.Reservation;
import com.trainreservation.entity.ReservationStatus;
import com.trainreservation.repository.PassengerRepository;
import com.trainreservation.repository.ReservationRepository;
import com.trainreservation.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@SpringBootTest
class BookingServiceTest {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    // Monday, 2026-12-28 10:00:00 IST
    private static final Instant FIXED_NOW = ZonedDateTime.of(2026, 12, 28, 10, 0, 0, 0, IST).toInstant();

    @Autowired
    private org.springframework.context.ApplicationContext applicationContext;

    @Autowired
    private BookingService bookingService;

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

    @MockitoBean
    private PnrGenerator pnrGenerator;

    @BeforeEach
    void setUp() {
        when(clock.getZone()).thenReturn(IST);
        when(clock.instant()).thenReturn(FIXED_NOW);

        AtomicInteger counter = new AtomicInteger(1000000000);
        when(pnrGenerator.generate()).thenAnswer(inv -> Integer.toString(counter.getAndIncrement()));

        passengerRepository.deleteAll();
        reservationRepository.deleteAll();
        userRepository.deleteAll();

        RegisterRequest registerRequest = new RegisterRequest();
        registerRequest.setFullName("Irfan Khan");
        registerRequest.setLoginId("irfan.khan");
        registerRequest.setPassword("Secret123");
        registerRequest.setConfirmPassword("Secret123");
        userService.register(registerRequest);
    }

    private BookingRequest validRequest(int passengerCount) {
        BookingRequest request = new BookingRequest();
        request.setTrainNumber("12951"); // MMCT -> NDLS, 1111111, departs MMCT at 17:00
        request.setClassType("3A");
        request.setJourneyDate(LocalDate.of(2026, 12, 29));
        request.setSourceCode("MMCT");
        request.setDestinationCode("NDLS");
        for (int i = 1; i <= passengerCount; i++) {
            char suffix = (char) ('A' + i - 1);
            request.getPassengers().add(new PassengerRequest("Passenger " + suffix, 20 + i, "Male"));
        }
        return request;
    }

    @Test
    void oneAndFourPassengersPass() {
        Reservation one = bookingService.createBooking("irfan.khan", validRequest(1));
        assertThat(one.getId()).isNotNull();
        assertThat(one.getPnr()).matches("^\\d{10}$");
        assertThat(one.getStatus()).isEqualTo(ReservationStatus.BOOKED);
        assertThat(one.getPassengers()).hasSize(1);

        Reservation four = bookingService.createBooking("irfan.khan", validRequest(4));
        assertThat(four.getPassengers()).hasSize(4);
        assertThat(passengerRepository.count()).isEqualTo(5);
    }

    @Test
    void zeroAndFivePassengersFail() {
        BookingRequest zero = validRequest(0);
        assertThatThrownBy(() -> bookingService.createBooking("irfan.khan", zero))
                .isInstanceOf(BookingValidationException.class);

        BookingRequest five = validRequest(5);
        assertThatThrownBy(() -> bookingService.createBooking("irfan.khan", five))
                .isInstanceOf(BookingValidationException.class);

        assertThat(reservationRepository.count()).isZero();
    }

    @Test
    void invalidPassengerItemAndClassFail() {
        BookingRequest badPassenger = validRequest(1);
        badPassenger.getPassengers().get(0).setAge(121);
        assertThatThrownBy(() -> bookingService.createBooking("irfan.khan", badPassenger))
                .isInstanceOf(BookingValidationException.class);

        BookingRequest badGender = validRequest(1);
        badGender.getPassengers().get(0).setGender("Unknown");
        assertThatThrownBy(() -> bookingService.createBooking("irfan.khan", badGender))
                .isInstanceOf(BookingValidationException.class);

        BookingRequest badClass = validRequest(1);
        badClass.setClassType("EC");
        assertThatThrownBy(() -> bookingService.createBooking("irfan.khan", badClass))
                .isInstanceOf(BookingValidationException.class);

        BookingRequest digitName = validRequest(1);
        digitName.getPassengers().get(0).setName("Passenger 1");
        assertThatThrownBy(() -> bookingService.createBooking("irfan.khan", digitName))
                .isInstanceOf(BookingValidationException.class)
                .hasMessageContaining("letters");
    }

    @Test
    void reverseRouteFails() {
        BookingRequest request = validRequest(1);
        request.setSourceCode("NDLS");
        request.setDestinationCode("MMCT");

        assertThatThrownBy(() -> bookingService.createBooking("irfan.khan", request))
                .isInstanceOf(BookingValidationException.class)
                .hasMessageContaining("after source");
    }

    @Test
    void nonRunningDayFailsIncludingJourneyDayOffset() {
        // 12301 has running_days = 1111101 (Friday = 0)
        // 2027-01-01 is Friday; boarding at HWH (journey_day=1) -> origin date is Friday -> fails
        BookingRequest fridayOrigin = validRequest(1);
        fridayOrigin.setTrainNumber("12301");
        fridayOrigin.setSourceCode("HWH");
        fridayOrigin.setDestinationCode("NDLS");
        fridayOrigin.setJourneyDate(LocalDate.of(2027, 1, 1));

        assertThatThrownBy(() -> bookingService.createBooking("irfan.khan", fridayOrigin))
                .isInstanceOf(BookingValidationException.class)
                .hasMessageContaining("does not run");

        // 2027-01-02 is Saturday; boarding at CNB (journey_day=2) -> origin date is Friday -> fails
        BookingRequest saturdayMidStop = validRequest(1);
        saturdayMidStop.setTrainNumber("12301");
        saturdayMidStop.setSourceCode("CNB");
        saturdayMidStop.setDestinationCode("NDLS");
        saturdayMidStop.setJourneyDate(LocalDate.of(2027, 1, 2));

        assertThatThrownBy(() -> bookingService.createBooking("irfan.khan", saturdayMidStop))
                .isInstanceOf(BookingValidationException.class)
                .hasMessageContaining("does not run");
    }

    @Test
    void departedTrainFails() {
        // 12002 departs NDLS at 06:00; FIXED_NOW is 10:00 on 2026-12-28
        BookingRequest departed = validRequest(1);
        departed.setTrainNumber("12002");
        departed.setSourceCode("NDLS");
        departed.setDestinationCode("RKMP");
        departed.setJourneyDate(LocalDate.of(2026, 12, 28));

        assertThatThrownBy(() -> bookingService.createBooking("irfan.khan", departed))
                .isInstanceOf(BookingValidationException.class)
                .hasMessageContaining("departed");
    }

    @Test
    void day60PassesAndDay61Fails() {
        LocalDate today = LocalDate.of(2026, 12, 28);

        BookingRequest day60 = validRequest(1);
        day60.setJourneyDate(today.plusDays(60));
        Reservation saved = bookingService.createBooking("irfan.khan", day60);
        assertThat(saved.getId()).isNotNull();

        BookingRequest day61 = validRequest(1);
        day61.setJourneyDate(today.plusDays(61));
        assertThatThrownBy(() -> bookingService.createBooking("irfan.khan", day61))
                .isInstanceOf(BookingValidationException.class)
                .hasMessageContaining("60 days");
    }

    @Test
    void pnrCollisionRetriesAndSucceeds() {
        when(pnrGenerator.generate())
                .thenReturn("1111111111")
                .thenReturn("1111111111")
                .thenReturn("2222222222");

        Reservation first = bookingService.createBooking("irfan.khan", validRequest(1));
        assertThat(first.getPnr()).isEqualTo("1111111111");

        Reservation second = bookingService.createBooking("irfan.khan", validRequest(1));
        assertThat(second.getPnr()).isEqualTo("2222222222");
    }

    @Test
    void failedPassengerSaveLeavesNoHalfBooking() {
        BookingRequest request = validRequest(2);
        // Bypass DTO validation to force a DB-level failure on the second passenger (name > VARCHAR(100))
        BookingService serviceWithoutBeanValidation = new BookingService(
                reservationRepository,
                applicationContext.getBean(com.trainreservation.repository.TrainRepository.class),
                applicationContext.getBean(com.trainreservation.repository.TrainStopRepository.class),
                userRepository,
                pnrGenerator,
                org.mockito.Mockito.mock(jakarta.validation.Validator.class),
                clock,
                60
        );
        request.getPassengers().get(1).setName("X".repeat(150));

        assertThatThrownBy(() -> serviceWithoutBeanValidation.createBooking("irfan.khan", request))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThat(reservationRepository.count()).isZero();
        assertThat(passengerRepository.count()).isZero();
    }
}
