package com.trainreservation.controller;

import com.trainreservation.dto.RegisterRequest;
import com.trainreservation.service.DuplicateLoginIdException;
import com.trainreservation.service.UserService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.nio.charset.StandardCharsets;

@Controller
public class RegistrationController {

    private final UserService userService;

    public RegistrationController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/register")
    public String showRegistrationForm(
            Authentication authentication,
            HttpServletResponse response,
            Model model
    ) {
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
        if (authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)) {
            return "redirect:/";
        }
        if (!model.containsAttribute("registerRequest")) {
            model.addAttribute("registerRequest", new RegisterRequest());
        }
        return "register";
    }

    @PostMapping("/register")
    public String registerUser(
            @Valid @ModelAttribute("registerRequest") RegisterRequest registerRequest,
            BindingResult bindingResult,
            RedirectAttributes redirectAttributes
    ) {
        if (registerRequest.getPassword() != null
                && registerRequest.getPassword().getBytes(StandardCharsets.UTF_8).length > UserService.MAX_PASSWORD_BYTES) {
            bindingResult.rejectValue("password", "password.tooLong", "Password must be at most 72 bytes");
        }

        if (registerRequest.getPassword() != null
                && registerRequest.getConfirmPassword() != null
                && !registerRequest.getPassword().equals(registerRequest.getConfirmPassword())) {
            bindingResult.rejectValue("confirmPassword", "password.mismatch", "Passwords do not match");
        }

        if (bindingResult.hasErrors()) {
            return "register";
        }

        try {
            userService.register(registerRequest);
        } catch (DuplicateLoginIdException ex) {
            bindingResult.rejectValue("loginId", "loginId.duplicate", "Login ID is already taken");
            return "register";
        }

        redirectAttributes.addFlashAttribute("successMessage", "Registration successful. Please log in.");
        return "redirect:/login";
    }
}
