package com.trainreservation.service;

import com.trainreservation.entity.User;
import com.trainreservation.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public CustomUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        String normalizedLoginId = UserService.normalizeLoginId(username);
        User user = userRepository.findByLoginId(normalizedLoginId)
                .orElseThrow(() -> new UsernameNotFoundException("Invalid login ID or password"));

        return org.springframework.security.core.userdetails.User.withUsername(user.getLoginId())
                .password(user.getPasswordHash())
                .roles("USER")
                .build();
    }
}
