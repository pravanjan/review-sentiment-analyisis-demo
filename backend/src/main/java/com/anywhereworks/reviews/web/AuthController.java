package com.anywhereworks.reviews.web;

import com.anywhereworks.reviews.auth.AuthInterceptor;
import com.anywhereworks.reviews.auth.TokenService;
import com.anywhereworks.reviews.repo.AccountRepository;
import com.anywhereworks.reviews.web.Dtos.AccountDto;
import com.anywhereworks.reviews.web.Dtos.LoginRequest;
import com.anywhereworks.reviews.web.Dtos.LoginResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class AuthController {

    private final AccountRepository accounts;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;

    public AuthController(AccountRepository accounts, PasswordEncoder passwordEncoder, TokenService tokenService) {
        this.accounts = accounts;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
    }

    @PostMapping("/auth/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest req) {
        var account = accounts.findByLoginEmailIgnoreCase(req.email().trim())
                .filter(a -> passwordEncoder.matches(req.password(), a.getPasswordHash()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));
        return new LoginResponse(tokenService.issue(account.getId()), AccountDto.from(account));
    }

    @PostMapping("/auth/logout")
    public void logout(@RequestHeader("Authorization") String header) {
        tokenService.revoke(header.substring(7).trim());
    }

    @GetMapping("/me")
    public AccountDto me(@RequestAttribute(AuthInterceptor.ACCOUNT_ID_ATTR) Long accountId) {
        return accounts.findById(accountId).map(AccountDto::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }
}
