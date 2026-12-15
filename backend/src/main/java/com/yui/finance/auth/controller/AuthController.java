package com.yui.finance.auth.controller;

import com.yui.finance.auth.dto.AuthResponse;
import com.yui.finance.auth.dto.LoginRequest;
import com.yui.finance.auth.dto.RegisterRequest;
import com.yui.finance.auth.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for authentication, customer registration, and active session inspection.
 */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication", description = "Kimlik dogrulama, kayit ve oturum yonetimi")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    @Operation(summary = "Kullanici girisi yapar ve JWT token doner")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @PostMapping("/register")
    @Operation(summary = "Yeni musteri kullanicisi olusturur ve JWT token doner")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @GetMapping("/me")
    @Operation(summary = "Giris yapmis kullanicinin oturum ozetini doner")
    public ResponseEntity<AuthResponse> me() {
        return ResponseEntity.ok(authService.currentSession());
    }
}
