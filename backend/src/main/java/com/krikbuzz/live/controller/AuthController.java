package com.krikbuzz.live.controller;

import com.krikbuzz.live.dto.AuthDtos.*;
import com.krikbuzz.live.security.CustomUserPrincipal;
import com.krikbuzz.live.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;
    public AuthController(AuthService authService) { this.authService = authService; }
    @PostMapping("/signup") public ResponseEntity<AuthResponse> signup(@Valid @RequestBody SignupRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.signup(req));
    }
    @PostMapping("/login") public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest req) {
        return ResponseEntity.ok(authService.login(req));
    }
    @GetMapping("/me") public ResponseEntity<UserDto> me(@AuthenticationPrincipal CustomUserPrincipal p) {
        return ResponseEntity.ok(authService.getUserProfile(p.getId()));
    }
}
