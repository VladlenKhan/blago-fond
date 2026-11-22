package ru.mirea.fund.web.controller;

import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import ru.mirea.fund.web.dto.AuthDtos;
import ru.mirea.fund.web.security.FundPrincipal;
import ru.mirea.fund.web.service.AuthService;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/login")
    @SecurityRequirements
    ResponseEntity<AuthDtos.Tokens> login(@Valid @RequestBody AuthDtos.Login input, HttpServletRequest request) {
        return tokens(auth.login(input, request.getRemoteAddr()));
    }

    @PostMapping("/refresh")
    @SecurityRequirements
    ResponseEntity<AuthDtos.Tokens> refresh(@Valid @RequestBody AuthDtos.Refresh input) {
        return tokens(auth.refresh(input.refreshToken()));
    }

    @PostMapping("/logout")
    ResponseEntity<Void> logout(@AuthenticationPrincipal FundPrincipal principal, @Valid @RequestBody AuthDtos.Refresh input) {
        auth.logout(principal, input.refreshToken());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    AuthDtos.User me(@AuthenticationPrincipal FundPrincipal principal) {
        return auth.current(principal);
    }

    @PostMapping("/password")
    ResponseEntity<AuthDtos.Tokens> password(@AuthenticationPrincipal FundPrincipal principal,
                                             @Valid @RequestBody AuthDtos.PasswordChange input) {
        return tokens(auth.changePassword(principal, input));
    }

    private ResponseEntity<AuthDtos.Tokens> tokens(AuthDtos.Tokens result) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(result);
    }
}
