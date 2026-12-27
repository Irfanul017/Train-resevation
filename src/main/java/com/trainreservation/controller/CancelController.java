package com.trainreservation.controller;

import com.trainreservation.entity.Reservation;
import com.trainreservation.service.BookingNotFoundException;
import com.trainreservation.service.BookingValidationException;
import com.trainreservation.service.CancellationService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.util.Optional;

@Controller
@RequestMapping("/cancel")
public class CancelController {

    private final CancellationService cancellationService;

    public CancelController(CancellationService cancellationService) {
        this.cancellationService = cancellationService;
    }

    @GetMapping
    public String showCancelPage(
            @RequestParam(value = "pnr", required = false) String pnr,
            Principal principal,
            Model model
    ) {
        if (pnr != null && !pnr.isBlank()) {
            String trimmedPnr = pnr.trim();
            model.addAttribute("pnr", trimmedPnr);

            if (!CancellationService.isValidPnrFormat(trimmedPnr)) {
                model.addAttribute("pnrError", "PNR must be exactly 10 digits");
            } else {
                Optional<Reservation> reservationOpt = cancellationService
                        .findOwnedReservation(principal.getName(), trimmedPnr);
                if (reservationOpt.isEmpty()) {
                    model.addAttribute("notFoundMessage", "No booking found");
                } else {
                    Reservation reservation = reservationOpt.get();
                    model.addAttribute("reservation", reservation);
                    cancellationService.getCancellationRefusalReason(reservation)
                            .ifPresent(reason -> model.addAttribute("cancellationBlockedReason", reason));
                }
            }
        }
        return "cancel";
    }

    @PostMapping("/{pnr}")
    public String cancelReservation(
            @PathVariable String pnr,
            Principal principal,
            RedirectAttributes redirectAttributes
    ) {
        String trimmedPnr = pnr == null ? "" : pnr.trim();
        try {
            cancellationService.cancelBooking(principal.getName(), trimmedPnr);
            redirectAttributes.addFlashAttribute("successMessage", "Booking cancelled successfully.");
        } catch (BookingNotFoundException ex) {
            redirectAttributes.addFlashAttribute("notFoundMessage", "No booking found");
        } catch (BookingValidationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }

        if (CancellationService.isValidPnrFormat(trimmedPnr)) {
            return "redirect:/cancel?pnr=" + trimmedPnr;
        }
        return "redirect:/cancel";
    }
}
