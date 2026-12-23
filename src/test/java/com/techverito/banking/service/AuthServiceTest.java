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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    AppUserRepository appUserRepository;

    @Mock
    PasswordEncoder passwordEncoder;

    @Mock
    JwtService jwtService;

    AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(appUserRepository, passwordEncoder, jwtService);
    }

    @Test
    void register_hashesPasswordAndReturnsToken() {
        RegisterRequest request = new RegisterRequest("alice", "secret123", "alice@example.com", null);
        when(appUserRepository.existsByUsername("alice")).thenReturn(false);
        when(passwordEncoder.encode("secret123")).thenReturn("$2a$hashed");
        when(appUserRepository.save(any(AppUser.class))).thenAnswer(inv -> inv.getArgument(0));
        when(jwtService.generateToken("alice", "USER")).thenReturn("jwt-token");

        AuthResponse response = authService.register(request);

        ArgumentCaptor<AppUser> captor = ArgumentCaptor.forClass(AppUser.class);
        verify(appUserRepository).save(captor.capture());
        AppUser saved = captor.getValue();
        assertEquals("$2a$hashed", saved.getPassword());
        assertNotEquals("secret123", saved.getPassword());
        assertEquals(Role.USER, saved.getRole());
        assertTrue(saved.isEnabled());
        assertEquals("jwt-token", response.token());
        assertEquals("alice", response.username());
        assertEquals("Bearer", response.tokenType());
    }

    @Test
    void register_duplicateUsername_throws() {
        when(appUserRepository.existsByUsername("alice")).thenReturn(true);

        RegisterRequest request = new RegisterRequest("alice", "secret123", null, Role.USER);

        assertThrows(DuplicateUsernameException.class, () -> authService.register(request));
        verify(appUserRepository, never()).save(any());
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    void login_correctCredentials_returnsToken() {
        AppUser user = AppUser.builder()
                .id(1L).username("alice").password("$2a$hashed").role(Role.ADMIN).enabled(true).build();
        when(appUserRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("secret123", "$2a$hashed")).thenReturn(true);
        when(jwtService.generateToken("alice", "ADMIN")).thenReturn("jwt-admin");

        AuthResponse response = authService.login(new LoginRequest("alice", "secret123"));

        assertEquals("jwt-admin", response.token());
        assertEquals("alice", response.username());
        assertEquals("Bearer", response.tokenType());
    }

    @Test
    void login_wrongPassword_throwsAuthenticationException() {
        AppUser user = AppUser.builder()
                .id(1L).username("alice").password("$2a$hashed").role(Role.USER).enabled(true).build();
        when(appUserRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "$2a$hashed")).thenReturn(false);

        assertThrows(InvalidCredentialsException.class,
                () -> authService.login(new LoginRequest("alice", "wrong")));
    }

    @Test
    void login_unknownUser_throwsSameException() {
        when(appUserRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        assertThrows(InvalidCredentialsException.class,
                () -> authService.login(new LoginRequest("ghost", "secret123")));
    }
}
