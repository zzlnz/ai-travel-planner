package com.travelplanner.auth;

import com.travelplanner.common.AuthContext;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public AuthService.AuthResponse register(@RequestBody AuthRequest request) {
        return authService.register(request.username(), request.password());
    }

    @PostMapping("/login")
    public AuthService.AuthResponse login(@RequestBody AuthRequest request) {
        return authService.login(request.username(), request.password());
    }

    @GetMapping("/me")
    public AuthService.UserView me() {
        return authService.currentUser(AuthContext.getUserId());
    }

    public record AuthRequest(String username, String password) {
    }
}
