package com.krikbuzz.live.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {
    private AuthDtos() {}
    public record SignupRequest(
            @NotBlank @Email @Size(max = 190) String email,
            @NotBlank @Size(min = 8, max = 128, message = "Password must be at least 8 characters") String password,
            @NotBlank @Size(min = 2, max = 100) String name) {}
    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {}
    public record UserDto(Long id, String email, String name, String role) {}
    public record AuthResponse(String token, UserDto user) {}
}
