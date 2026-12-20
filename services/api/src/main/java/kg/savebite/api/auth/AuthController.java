package kg.savebite.api.auth;

import jakarta.validation.Valid;
import kg.savebite.api.auth.AuthDtos.AuthResponse;
import kg.savebite.api.auth.AuthDtos.LoginRequest;
import kg.savebite.api.auth.AuthDtos.RegisterRequest;
import kg.savebite.api.auth.AuthDtos.UserDto;
import kg.savebite.api.shared.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/auth/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @GetMapping("/users/me")
    public UserDto me() {
        return authService.me(CurrentUser.get().id());
    }
}
