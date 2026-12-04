package com.chesssense.backend.controller;

import com.chesssense.backend.dto.AuthResponse;
import com.chesssense.backend.dto.ChangePasswordRequest;
import com.chesssense.backend.dto.LoginRequest;
import com.chesssense.backend.dto.RegisterRequest;
import com.chesssense.backend.dto.UpdateProfileRequest;
import com.chesssense.backend.dto.UserResponse;
import com.chesssense.backend.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication", description = "Registration, login and the signed-in user's profile")
public class AuthController {

    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @Operation(summary = "Create a player account and sign in")
    @SecurityRequirements
    @ApiResponse(responseCode = "201", description = "Account created, token issued")
    @ApiResponse(responseCode = "400", description = "Validation failed")
    @ApiResponse(responseCode = "409", description = "Email or username already in use")
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return auth.register(request);
    }

    @Operation(summary = "Sign in with email and password")
    @SecurityRequirements
    @ApiResponse(responseCode = "200", description = "Token issued")
    @ApiResponse(responseCode = "401", description = "Invalid email or password")
    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return auth.login(request);
    }

    @Operation(summary = "The signed-in user's profile")
    @ApiResponse(responseCode = "401", description = "Not signed in")
    @GetMapping("/me")
    public UserResponse me() {
        return auth.me();
    }

    @Operation(summary = "Change the signed-in user's username")
    @ApiResponse(responseCode = "409", description = "Username already taken")
    @PutMapping("/me")
    public UserResponse updateProfile(@Valid @RequestBody UpdateProfileRequest request) {
        return auth.updateProfile(request);
    }

    @Operation(summary = "Change the signed-in user's password")
    @ApiResponse(responseCode = "204", description = "Password changed")
    @ApiResponse(responseCode = "400", description = "Current password wrong or new password invalid")
    @PutMapping("/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        auth.changePassword(request);
    }
}
