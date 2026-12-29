package com.nova.auth.controller;

import com.nova.auth.dto.AuthResponse;
import com.nova.auth.dto.LoginRequest;
import com.nova.auth.dto.RegisterRequest;
import com.nova.auth.dto.RefreshRequest;
import com.nova.auth.dto.UserResponse;
import com.nova.auth.dto.RegistrationResponse;
import com.nova.auth.dto.EmailRequest;
import com.nova.auth.dto.TokenRequest;
import com.nova.auth.dto.PasswordResetRequest;
import com.nova.auth.dto.ActionMessageResponse;
import com.nova.auth.service.AccountActionService;
import com.nova.auth.service.LoginRateLimiter;
import com.nova.auth.service.AuthService;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class AuthController {
    private final AuthService auth;
    private final AccountActionService accountActions;
    private final LoginRateLimiter loginRateLimiter;

    public AuthController(AuthService auth, AccountActionService accountActions, LoginRateLimiter loginRateLimiter) {
        this.auth = auth;
        this.accountActions = accountActions;
        this.loginRateLimiter = loginRateLimiter;
    }

    @PostMapping("/auth/register")
    public RegistrationResponse register(@Valid @RequestBody RegisterRequest request) {
        return auth.register(request);
    }

    @PostMapping("/auth/email-verification/request")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ActionMessageResponse requestEmailVerification(@Valid @RequestBody EmailRequest request,
                                                          HttpServletRequest servletRequest) {
        loginRateLimiter.consumeEmailAction(servletRequest.getRemoteAddr());
        accountActions.requestVerification(request.email());
        return new ActionMessageResponse("If the account needs verification, a one-time link will be sent.");
    }

    @PostMapping("/auth/email-verification/confirm")
    public ActionMessageResponse confirmEmailVerification(@Valid @RequestBody TokenRequest request) {
        accountActions.confirmVerification(request.token());
        return new ActionMessageResponse("Email address verified. You can now sign in.");
    }

    @PostMapping("/auth/password-reset/request")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ActionMessageResponse requestPasswordReset(@Valid @RequestBody EmailRequest request,
                                                      HttpServletRequest servletRequest) {
        loginRateLimiter.consumeEmailAction(servletRequest.getRemoteAddr());
        accountActions.requestPasswordReset(request.email());
        return new ActionMessageResponse("If the account exists, a password reset link will be sent.");
    }

    @PostMapping("/auth/password-reset/confirm")
    public ActionMessageResponse resetPassword(@Valid @RequestBody PasswordResetRequest request) {
        accountActions.resetPassword(request.token(), request.newPassword());
        return new ActionMessageResponse("Password changed. Sign in with your new password.");
    }

    @PostMapping("/auth/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest servletRequest) {
        return auth.login(request, servletRequest.getRemoteAddr());
    }

    @PostMapping("/auth/refresh")
    public AuthResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return auth.refresh(request.refreshToken());
    }

    @PostMapping("/auth/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody RefreshRequest request, @AuthenticationPrincipal Jwt jwt) {
        auth.logout(request.refreshToken(), jwt == null ? null : jwt.getId(), jwt == null ? null : jwt.getExpiresAt());
    }

    @GetMapping("/users/me")
    public UserResponse currentUser(@AuthenticationPrincipal Jwt jwt) {
        return auth.currentUser(jwt.getSubject());
    }
}
