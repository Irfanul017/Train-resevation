package com.trainreservation.controller;

import com.trainreservation.repository.UserRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.security.Principal;

@Controller
public class HomeController {

    private final UserRepository userRepository;

    public HomeController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @GetMapping("/")
    public String home(Principal principal, Model model) {
        String loginId = principal.getName();
        String fullName = userRepository.findByLoginId(loginId)
                .map(user -> user.getFullName())
                .orElse(loginId);
        model.addAttribute("fullName", fullName);
        model.addAttribute("loginId", loginId);
        return "home";
    }
}
