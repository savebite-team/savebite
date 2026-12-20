package kg.savebite.api.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public final class AuthDtos {
    private AuthDtos() {}

    public enum AccountType { CUSTOMER, BUSINESS }

    public record RegisterRequest(
            @NotBlank @Email @Size(max = 255) String email,
            @NotBlank @Size(min = 8, max = 100) String password,
            @NotBlank @Size(max = 120) String fullName,
            @NotNull AccountType accountType) {}

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {}

    public record UserDto(UUID id, String email, String fullName, Role role) {
        static UserDto from(UserAccount u) {
            return new UserDto(u.getId(), u.getEmail(), u.getFullName(), u.getRole());
        }
    }

    public record AuthResponse(String accessToken, String tokenType, long expiresInSeconds, UserDto user) {}
}
