package com.trainreservation.service;

import com.trainreservation.entity.Reservation;
import com.trainreservation.entity.ReservationStatus;
import com.trainreservation.entity.TrainStop;
import com.trainreservation.entity.User;
import com.trainreservation.repository.ReservationRepository;
import com.trainreservation.repository.TrainStopRepository;
import com.trainreservation.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
public class CancellationService {

    private static final Pattern TEN_DIGITS = Pattern.compile("^\\d{10}$");

    private final ReservationRepository reservationRepository;
    private final TrainStopRepository trainStopRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    public CancellationService(
            ReservationRepository reservationRepository,
            TrainStopRepository trainStopRepository,
            UserRepository userRepository,
            Clock clock
    ) {
        this.reservationRepository = reservationRepository;
        this.trainStopRepository = trainStopRepository;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    public static boolean isValidPnrFormat(String pnr) {
        return pnr != null && TEN_DIGITS.matcher(pnr.trim()).matches();
    }

    @Transactional(readOnly = true)
    public Optional<Reservation> findOwnedReservation(String loginId, String pnr) {
        if (!isValidPnrFormat(pnr)) {
            return Optional.empty();
        }
        User user = userRepository.findByLoginId(UserService.normalizeLoginId(loginId)).orElse(null);
        if (user == null) {
            return Optional.empty();
        }
        return reservationRepository.findWithDetailsByPnrAndUserId(pnr.trim(), user.getId());
    }

    @Transactional(readOnly = true)
    public Optional<String> getCancellationRefusalReason(Reservation reservation) {
        if (reservation.getStatus() != ReservationStatus.BOOKED) {
            return Optional.of("This booking is already cancelled.");
        }

        LocalDateTime departureDateTime = findSourceDepartureDateTime(reservation);
        if (departureDateTime == null || !departureDateTime.isAfter(LocalDateTime.now(clock))) {
            return Optional.of("Cannot cancel after the train has departed from the source station.");
        }

        return Optional.empty();
    }

    @Transactional
    public Reservation cancelBooking(String loginId, String pnr) {
        if (!isValidPnrFormat(pnr)) {
            throw new BookingValidationException("pnr", "PNR must be exactly 10 digits");
        }

        User user = userRepository.findByLoginId(UserService.normalizeLoginId(loginId))
                .orElseThrow(BookingNotFoundException::new);

        Reservation reservation = reservationRepository.findWithDetailsByPnrAndUserId(pnr.trim(), user.getId())
                .orElseThrow(BookingNotFoundException::new);

        Optional<String> refusalReason = getCancellationRefusalReason(reservation);
        if (refusalReason.isPresent()) {
            throw new BookingValidationException("pnr", refusalReason.get());
        }

        reservation.cancel(LocalDateTime.now(clock));
        return reservationRepository.save(reservation);
    }

    private LocalDateTime findSourceDepartureDateTime(Reservation reservation) {
        Optional<TrainStop> sourceStop = trainStopRepository
                .findByTrainTrainNumberOrderBySequenceAsc(reservation.getTrain().getTrainNumber())
                .stream()
                .filter(stop -> stop.getStationCode().equalsIgnoreCase(reservation.getSourceCode()))
                .findFirst();

        if (sourceStop.isEmpty()) {
            return null;
        }
        LocalTime departureTime = sourceStop.get().getDepartureTime();
        if (departureTime == null) {
            return null;
        }
        return LocalDateTime.of(reservation.getJourneyDate(), departureTime);
    }
}
