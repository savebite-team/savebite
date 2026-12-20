package kg.savebite.api.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import kg.savebite.api.auth.AuthDtos.AuthResponse;
import kg.savebite.api.auth.AuthDtos.LoginRequest;
import kg.savebite.api.auth.AuthDtos.RegisterRequest;
import kg.savebite.api.auth.AuthDtos.UserDto;
import kg.savebite.api.shared.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final Clock clock;
    private final Duration accessTokenTtl;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, JwtEncoder jwtEncoder, Clock clock,
                       @Value("${savebite.jwt.access-token-minutes}") long accessTokenMinutes) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.clock = clock;
        this.accessTokenTtl = Duration.ofMinutes(accessTokenMinutes);
    }

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        users.findByEmailIgnoreCase(req.email()).ifPresent(u -> {
            throw ApiException.conflict("EMAIL_TAKEN", "Email is already registered");
        });
        // Роль BUSINESS_OWNER даёт право создавать организации. Права внутри организации — через memberships.
        Role role = req.accountType() == AuthDtos.AccountType.BUSINESS ? Role.BUSINESS_OWNER : Role.CUSTOMER;
        UserAccount user = new UserAccount(UUID.randomUUID(), req.email().trim(),
                passwordEncoder.encode(req.password()), req.fullName().trim(), role, clock.instant());
        users.save(user);
        return issue(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest req) {
        UserAccount user = users.findByEmailIgnoreCase(req.email())
                .filter(u -> passwordEncoder.matches(req.password(), u.getPasswordHash()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS",
                        "Invalid email or password"));
        return issue(user);
    }

    @Transactional(readOnly = true)
    public UserDto me(UUID userId) {
        return users.findById(userId).map(UserDto::from).orElseThrow(() -> ApiException.notFound("User"));
    }

    private AuthResponse issue(UserAccount user) {
        Instant now = clock.instant();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("savebite-api")
                .subject(user.getId().toString())
                .issuedAt(now)
                .expiresAt(now.plus(accessTokenTtl))
                .claim("role", user.getRole().name())
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new AuthResponse(token, "Bearer", accessTokenTtl.toSeconds(), UserDto.from(user));
    }
}
