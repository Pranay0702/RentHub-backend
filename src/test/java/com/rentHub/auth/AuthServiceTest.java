package com.rentHub.auth;

import com.rentHub.auth.dto.RegisterRequest;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.auth.security.JwtService;
import com.rentHub.auth.service.AuthService;
import com.rentHub.shared.exception.BadRequestException;
import com.rentHub.shared.service.EmailService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock UserRepository userRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock JwtService jwtService;
    @Mock AuthenticationManager authenticationManager;
    @Mock UserDetailsService userDetailsService;
    @Mock EmailService emailService;

    @InjectMocks AuthService authService;

    @Test
    void register_withDuplicateEmail_throwsBadRequestException() {
        RegisterRequest req = new RegisterRequest();
        req.setEmail("apple@gmail.com");
        req.setFullName("Test User");
        req.setPassword("password123");
        req.setPhone("0000000000");

        when(userRepository.existsByEmail("test@test.com")).thenReturn(true);

        BadRequestException ex = assertThrows(
                BadRequestException.class,
                () -> authService.register(req)
        );

        assertEquals("Email already exists", ex.getMessage());
        verify(userRepository, never()).save(any());
    }

    @Test
    void register_withValidData_savesUser() {
        RegisterRequest req = new RegisterRequest();
        req.setEmail("new@test.com");
        req.setFullName("New User");
        req.setPassword("password123");
        req.setPhone("9999999999");

        when(userRepository.existsByEmail(anyString())).thenReturn(false);
        when(passwordEncoder.encode(anyString())).thenReturn("encoded");

        // ✅ Use FULLY QUALIFIED NAME for your entity
        com.rentHub.auth.entity.User savedUser =
                com.rentHub.auth.entity.User.builder()
                        .id(1L)
                        .email("new@test.com")
                        .fullName("New User")
                        .password("encoded")
                        .phone("9999999999")
                        .role(com.rentHub.auth.entity.User.Role.STUDENT)
                        .build();

        when(userRepository.save(any())).thenReturn(savedUser);

        // ✅ Proper UserDetails object (Spring Security)
        UserDetails userDetails =
                org.springframework.security.core.userdetails.User.builder()
                        .username("new@test.com")
                        .password("encoded")
                        .authorities(List.of(
                                new SimpleGrantedAuthority("ROLE_STUDENT")
                        ))
                        .build();

        when(userDetailsService.loadUserByUsername(anyString()))
                .thenReturn(userDetails);

        when(jwtService.generateToken(any())).thenReturn("token");

        var response = authService.register(req);

        assertNotNull(response.getToken());
        assertEquals("new@test.com", response.getEmail());

        verify(userRepository).save(any(com.rentHub.auth.entity.User.class));
    }
}