package com.techverito.banking.service;

import com.techverito.banking.auth.JwtService;
import com.techverito.banking.dto.AuthResponse;
import com.techverito.banking.dto.LoginRequest;
import com.techverito.banking.dto.RegisterRequest;
import com.techverito.banking.entity.AppUser;
import com.techverito.banking.entity.Role;
import com.techverito.banking.exception.DuplicateUsernameException;
import com.techverito.banking.exception.InvalidCredentialsException;
import com.techverito.banking.repository.AppUserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AuthService {

    private final AppUserRepository appUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(AppUserRepository appUserRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService) {
        this.appUserRepository = appUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public AuthResponse register(RegisterRequest request) {
        if (appUserRepository.existsByUsername(request.username())) {
            throw new DuplicateUsernameException(request.username());
        }
        Role role = request.role() != null ? request.role() : Role.USER;
        AppUser user = AppUser.builder()
                .username(request.username())
                .email(request.email())
                .password(passwordEncoder.encode(request.password()))
                .role(role)
                .enabled(true)
                .build();
        AppUser saved = appUserRepository.save(user);
        String token = jwtService.generateToken(saved.getUsername(), saved.getRole().name());
        return AuthResponse.bearer(token, saved.getUsername());
    }

    public AuthResponse login(LoginRequest request) {
        AppUser user = appUserRepository.findByUsername(request.username())
                .orElseThrow(InvalidCredentialsException::new);
        if (!user.isEnabled() || !passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new InvalidCredentialsException();
        }
        String token = jwtService.generateToken(user.getUsername(), user.getRole().name());
        return AuthResponse.bearer(token, user.getUsername());
    }
}
