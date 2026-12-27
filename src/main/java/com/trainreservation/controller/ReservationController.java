package com.trainreservation.controller;

import com.trainreservation.dto.BookingRequest;
import com.trainreservation.dto.PassengerRequest;
import com.trainreservation.dto.TrainLookupResponse;
import com.trainreservation.entity.Reservation;
import com.trainreservation.entity.User;
import com.trainreservation.repository.ReservationRepository;
import com.trainreservation.repository.UserRepository;
import com.trainreservation.service.BookingService;
import com.trainreservation.service.BookingValidationException;
import com.trainreservation.service.TrainLookupService;
import com.trainreservation.service.UserService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Controller
@RequestMapping("/reservations")
public class ReservationController {

    private static final String SESSION_TOKENS_KEY = "BOOKING_FORM_TOKENS";

    private final BookingService bookingService;
    private final TrainLookupService trainLookupService;
    private final ReservationRepository reservationRepository;
    private final UserRepository userRepository;
    private final Clock clock;
    private final int maxDaysAhead;

    public ReservationController(
            BookingService bookingService,
            TrainLookupService trainLookupService,
            ReservationRepository reservationRepository,
            UserRepository userRepository,
            Clock clock,
            @Value("${app.booking.max-days-ahead:60}") int maxDaysAhead
    ) {
        this.bookingService = bookingService;
        this.trainLookupService = trainLookupService;
        this.reservationRepository = reservationRepository;
        this.userRepository = userRepository;
        this.clock = clock;
        this.maxDaysAhead = maxDaysAhead;
    }

    @GetMapping
    public String listBookings(Principal principal, Model model) {
        User user = userRepository.findByLoginId(UserService.normalizeLoginId(principal.getName()))
                .orElse(null);
        List<Reservation> reservations = (user == null)
                ? List.of()
                : reservationRepository.findByUserIdOrderByCreatedAtDescIdDesc(user.getId());
        model.addAttribute("reservations", reservations);
        return "reservations/list";
    }

    @GetMapping("/new")
    public String showBookingForm(Model model, HttpSession session) {
        BookingRequest bookingRequest = new BookingRequest();
        bookingRequest.getPassengers().add(new PassengerRequest());
        model.addAttribute("bookingRequest", bookingRequest);
        model.addAttribute("formToken", issueFormToken(session));
        addDateBounds(model);
        return "reservations/new";
    }

    @PostMapping
    public String createBooking(
            @Valid @ModelAttribute("bookingRequest") BookingRequest bookingRequest,
            BindingResult bindingResult,
            @RequestParam(value = "formToken", required = false) String formToken,
            HttpSession session,
            Principal principal,
            Model model,
            RedirectAttributes redirectAttributes
    ) {
        if (!consumeFormToken(session, formToken)) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "This booking form was already submitted or expired. Please try again.");
            return "redirect:/reservations/new";
        }

        if (!bindingResult.hasErrors()) {
            try {
                Reservation reservation = bookingService.createBooking(principal.getName(), bookingRequest);
                return "redirect:/reservations/" + reservation.getPnr();
            } catch (BookingValidationException ex) {
                rejectFieldOrGlobal(bindingResult, ex);
            }
        }

        populateTrainContext(bookingRequest, model);
        model.addAttribute("formToken", issueFormToken(session));
        addDateBounds(model);
        return "reservations/new";
    }

    @GetMapping("/{pnr}")
    public String showConfirmation(@PathVariable String pnr, Principal principal, Model model) {
        User user = userRepository.findByLoginId(UserService.normalizeLoginId(principal.getName()))
                .orElse(null);

        Reservation reservation = (user == null)
                ? null
                : reservationRepository.findWithDetailsByPnrAndUserId(pnr, user.getId()).orElse(null);

        model.addAttribute("reservation", reservation);
        return "reservations/confirmation";
    }

    private void addDateBounds(Model model) {
        LocalDate today = LocalDate.now(clock);
        model.addAttribute("minJourneyDate", today);
        model.addAttribute("maxJourneyDate", today.plusDays(maxDaysAhead));
    }

    private void populateTrainContext(BookingRequest bookingRequest, Model model) {
        if (bookingRequest.getPassengers() == null || bookingRequest.getPassengers().isEmpty()) {
            bookingRequest.getPassengers().add(new PassengerRequest());
        }
        Optional<TrainLookupResponse> trainOpt = trainLookupService.findTrainByNumber(bookingRequest.getTrainNumber());
        trainOpt.ifPresent(train -> {
            model.addAttribute("trainName", train.trainName());
            model.addAttribute("stops", train.stops());
        });
    }

    private void rejectFieldOrGlobal(BindingResult bindingResult, BookingValidationException ex) {
        String field = ex.getField();
        if (field != null && Set.of(
                "trainNumber", "classType", "journeyDate", "sourceCode", "destinationCode", "passengers"
        ).contains(field)) {
            bindingResult.rejectValue(field, "booking.invalid", ex.getMessage());
        } else {
            bindingResult.reject("booking.invalid", ex.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    private String issueFormToken(HttpSession session) {
        String token = UUID.randomUUID().toString();
        synchronized (session) {
            Set<String> tokens = (Set<String>) session.getAttribute(SESSION_TOKENS_KEY);
            if (tokens == null) {
                tokens = new HashSet<>();
                session.setAttribute(SESSION_TOKENS_KEY, tokens);
            }
            tokens.add(token);
        }
        return token;
    }

    @SuppressWarnings("unchecked")
    private boolean consumeFormToken(HttpSession session, String token) {
        if (token == null || token.isBlank()) {
            return false;
        }
        synchronized (session) {
            Set<String> tokens = (Set<String>) session.getAttribute(SESSION_TOKENS_KEY);
            return tokens != null && tokens.remove(token);
        }
    }
}
