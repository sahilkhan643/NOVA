package com.nova.integration;

import com.nova.auth.dto.LoginRequest;
import com.nova.auth.dto.RegisterRequest;
import com.nova.auth.service.AccountActionService;
import com.nova.auth.service.AuthService;
import com.nova.support.IsolatedDatabaseSupport;
import java.util.UUID;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties = "nova.email.enabled=true")
@ActiveProfiles("cloud")
@EnabledIfEnvironmentVariable(named = "NOVA_ISOLATED_TEST_DATABASE", matches = "true")
class AccountMailIntegrationTest extends IsolatedDatabaseSupport {
    @Autowired AuthService auth;
    @Autowired AccountActionService actions;
    @MockitoBean JavaMailSender mail;

    private String token(SimpleMailMessage message, String parameter) {
        var match = Pattern.compile(parameter + "=([A-Za-z0-9_-]+)").matcher(message.getText());
        assertTrue(match.find(), "One-time link missing from isolated mail");
        return match.group(1);
    }

    @Test
    void verificationAndPasswordResetConsumeOneTimeLinks() {
        String email = UUID.randomUUID() + "@example.test";
        String password = "Isolated-Test-Password-492!";
        assertTrue(auth.register(new RegisterRequest(email, password, "Mail test", null)).emailVerificationRequired());
        var messages = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mail).send(messages.capture());
        String verification = token(messages.getValue(), "verifyEmail");
        actions.confirmVerification(verification);
        assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> actions.confirmVerification(verification));
        var session = auth.login(new LoginRequest(email, password), "127.0.0.1");
        actions.requestPasswordReset(email);
        verify(mail, times(2)).send(messages.capture());
        String reset = token(messages.getValue(), "resetPassword");
        actions.resetPassword(reset, "New-Isolated-Password-492!");
        assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> actions.resetPassword(reset, password));
        assertNotNull(auth.login(new LoginRequest(email, "New-Isolated-Password-492!"), "127.0.0.1"));
        assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> auth.refresh(session.refreshToken()));
    }
}
