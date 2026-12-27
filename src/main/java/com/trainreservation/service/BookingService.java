package com.trainreservation.service;

import com.trainreservation.dto.BookingRequest;
import com.trainreservation.dto.PassengerRequest;
import com.trainreservation.entity.Passenger;
import com.trainreservation.entity.Reservation;
import com.trainreservation.entity.ReservationStatus;
import com.trainreservation.entity.Train;
import com.trainreservation.entity.TrainStop;
import com.trainreservation.entity.User;
import com.trainreservation.repository.ReservationRepository;
import com.trainreservation.repository.TrainRepository;
import com.trainreservation.repository.TrainStopRepository;
import com.trainreservation.repository.UserRepository;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

@Service
public class BookingService {

    private static final int MAX_PNR_ATTEMPTS = 25;

    private final ReservationRepository reservationRepository;
    private final TrainRepository trainRepository;
    private final TrainStopRepository trainStopRepository;
    private final UserRepository userRepository;
    private final PnrGenerator pnrGenerator;
    private final Validator validator;
    private final Clock clock;
    private final int maxDaysAhead;

    public BookingService(
            ReservationRepository reservationRepository,
            TrainRepository trainRepository,
            TrainStopRepository trainStopRepository,
            UserRepository userRepository,
            PnrGenerator pnrGenerator,
            Validator validator,
            Clock clock,
            @Value("${app.booking.max-days-ahead:60}") int maxDaysAhead
    ) {
        this.reservationRepository = reservationRepository;
        this.trainRepository = trainRepository;
        this.trainStopRepository = trainStopRepository;
        this.userRepository = userRepository;
        this.pnrGenerator = pnrGenerator;
        this.validator = validator;
        this.clock = clock;
        this.maxDaysAhead = maxDaysAhead;
    }

    @Transactional
    public Reservation createBooking(String loginId, BookingRequest request) {
        validateBeanConstraints(request);

        User user = userRepository.findByLoginId(UserService.normalizeLoginId(loginId))
                .orElseThrow(() -> new BookingValidationException("user", "User account not found"));

        Train train = trainRepository.findById(request.getTrainNumber().trim())
                .orElseThrow(() -> new BookingValidationException("trainNumber", "Train not found"));

        List<TrainStop> stops = trainStopRepository.findByTrainTrainNumberOrderBySequenceAsc(train.getTrainNumber());
        TrainStop sourceStop = findStop(stops, request.getSourceCode(), "sourceCode", "Invalid source station");
        TrainStop destinationStop = findStop(stops, request.getDestinationCode(), "destinationCode",
                "Invalid destination station");

        if (sourceStop.getSequence() >= destinationStop.getSequence()) {
            throw new BookingValidationException("destinationCode",
                    "Destination station must come after source station");
        }

        validateJourneyDateAndDeparture(train, sourceStop, request.getJourneyDate());

        String pnr = generateUniquePnr();
        Reservation reservation = new Reservation(
                pnr,
                user,
                train,
                request.getClassType().trim(),
                request.getJourneyDate(),
                sourceStop.getStationCode(),
                destinationStop.getStationCode(),
                ReservationStatus.BOOKED,
                LocalDateTime.now(clock)
        );

        for (PassengerRequest passengerReq : request.getPassengers()) {
            reservation.addPassenger(new Passenger(
                    passengerReq.getName().trim(),
                    passengerReq.getAge(),
                    passengerReq.getGender().trim()
            ));
        }

        return reservationRepository.save(reservation);
    }

    private void validateBeanConstraints(BookingRequest request) {
        if (request == null) {
            throw new BookingValidationException("booking", "Booking request is required");
        }
        Set<ConstraintViolation<BookingRequest>> violations = validator.validate(request);
        if (!violations.isEmpty()) {
            ConstraintViolation<BookingRequest> first = violations.iterator().next();
            throw new BookingValidationException(first.getPropertyPath().toString(), first.getMessage());
        }
    }

    private TrainStop findStop(List<TrainStop> stops, String stationCode, String field, String errorMessage) {
        String normalizedCode = stationCode == null ? "" : stationCode.trim();
        return stops.stream()
                .filter(stop -> stop.getStationCode().equalsIgnoreCase(normalizedCode))
                .findFirst()
                .orElseThrow(() -> new BookingValidationException(field, errorMessage));
    }

    private void validateJourneyDateAndDeparture(Train train, TrainStop sourceStop, LocalDate journeyDate) {
        LocalDate today = LocalDate.now(clock);
        if (journeyDate.isBefore(today)) {
            throw new BookingValidationException("journeyDate", "Journey date cannot be in the past");
        }
        if (journeyDate.isAfter(today.plusDays(maxDaysAhead))) {
            throw new BookingValidationException("journeyDate",
                    "Journey date cannot be more than " + maxDaysAhead + " days ahead");
        }

        LocalDate originDepartureDate = journeyDate.minusDays(sourceStop.getJourneyDay() - 1L);
        int dayIndex = originDepartureDate.getDayOfWeek().getValue() % 7; // Sunday=0 .. Saturday=6
        if (train.getRunningDays().charAt(dayIndex) != '1') {
            throw new BookingValidationException("journeyDate", "Train does not run on the selected date");
        }

        LocalTime departureTime = sourceStop.getDepartureTime();
        if (departureTime == null) {
            throw new BookingValidationException("sourceCode", "Selected source station has no departure time");
        }
        LocalDateTime departureDateTime = LocalDateTime.of(journeyDate, departureTime);
        if (!departureDateTime.isAfter(LocalDateTime.now(clock))) {
            throw new BookingValidationException("journeyDate", "Train has already departed from the source station");
        }
    }

    private String generateUniquePnr() {
        for (int attempt = 0; attempt < MAX_PNR_ATTEMPTS; attempt++) {
            String candidate = pnrGenerator.generate();
            if (!reservationRepository.existsByPnr(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Unable to generate a unique 10-digit PNR");
    }
}
