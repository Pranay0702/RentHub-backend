package com.rentHub.auth;

import com.rentHub.auth.dto.LoginRequest;
import com.rentHub.auth.dto.RegisterRequest;
import com.rentHub.auth.entity.User;
import com.rentHub.auth.repository.LandlordProfileRepository;
import com.rentHub.auth.repository.StudentProfileRepository;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.auth.security.JwtService;
import com.rentHub.auth.service.AuthService;
import com.rentHub.shared.exception.BadRequestException;
import com.rentHub.shared.service.EmailService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock UserRepository userRepository;
    @Mock StudentProfileRepository studentProfileRepository;
    @Mock LandlordProfileRepository landlordProfileRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock JwtService jwtService;
    @Mock AuthenticationManager authenticationManager;
    @Mock UserDetailsService userDetailsService;
    @Mock EmailService emailService;

    @InjectMocks AuthService authService;

    private static RegisterRequest request(User.Role role) {
        RegisterRequest req = new RegisterRequest();
        req.setEmail("Test@Test.com");
        req.setPassword("password123");
        req.setFullName("Test");
        req.setRole(role);
        return req;
    }

    @Test
    void register_success_hashesPasswordAndNormalisesInput() {
        RegisterRequest req = request(User.Role.STUDENT);
        req.setPhone("");
        when(passwordEncoder.encode("password123")).thenReturn("hash");
        when(jwtService.generateToken(any())).thenReturn("jwt");

        var response = authService.register(req);

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertEquals("test@test.com", saved.getValue().getEmail());
        assertEquals("hash", saved.getValue().getPasswordHash());
        assertNull(saved.getValue().getPhone(), "blank phone must not be stored in a unique column");
        assertEquals("jwt", response.getToken());
        verify(studentProfileRepository).save(any());
    }

    @Test
    void register_duplicateEmail_isRejected() {
        when(userRepository.existsByEmailIgnoreCase("test@test.com")).thenReturn(true);
        assertThrows(BadRequestException.class, () -> authService.register(request(User.Role.STUDENT)));
        verify(userRepository, never()).save(any());
    }

    @Test
    void register_asAdmin_isRejected() {
        assertThrows(BadRequestException.class, () -> authService.register(request(User.Role.ADMIN)));
        verify(userRepository, never()).save(any());
    }

    @Test
    void login_success_returnsToken() {
        LoginRequest req = new LoginRequest();
        req.setEmail("a@b.com");
        req.setPassword("secret1");
        when(userRepository.findByEmail("a@b.com")).thenReturn(Optional.of(
                User.builder().email("a@b.com").role(User.Role.LANDLORD).build()));
        when(jwtService.generateToken(any())).thenReturn("jwt");
        assertEquals("jwt", authService.login(req).getToken());
    }

    @Test
    void login_wrongPassword_fails() {
        LoginRequest req = new LoginRequest();
        req.setEmail("a@b.com");
        req.setPassword("wrong");
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("bad"));
        assertThrows(BadCredentialsException.class, () -> authService.login(req));
        verify(jwtService, never()).generateToken(any());
    }

    @Test
    void passwordReset_storesOnlyAHashAndAcceptsTheMailedToken() {
        User user = User.builder().email("a@b.com").build();
        when(userRepository.findByEmail("a@b.com")).thenReturn(Optional.of(user));
        authService.forgotPassword("a@b.com");

        ArgumentCaptor<String> token = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendPasswordResetEmail(any(), token.capture(), any());
        assertNotEquals(token.getValue(), user.getResetToken());

        when(userRepository.findByResetToken(user.getResetToken())).thenReturn(Optional.of(user));
        when(passwordEncoder.encode("newpass1")).thenReturn("newhash");
        authService.resetPassword(token.getValue(), "newpass1");
        assertEquals("newhash", user.getPasswordHash());
        assertNull(user.getResetToken(), "a token works once");
    }

    @Test
    void resetPassword_expiredToken_isRejected() {
        User user = User.builder().passwordHash("old").resetTokenExpiry(LocalDateTime.now().minusMinutes(1)).build();
        when(userRepository.findByResetToken(anyString())).thenReturn(Optional.of(user));
        assertThrows(BadRequestException.class, () -> authService.resetPassword("t", "newpass1"));
        assertEquals("old", user.getPasswordHash());
    }
}
