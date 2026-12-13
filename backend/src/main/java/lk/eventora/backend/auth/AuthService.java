package lk.eventora.backend.auth;

import java.nio.charset.StandardCharsets;
import lk.eventora.backend.auth.dto.AuthResponse;
import lk.eventora.backend.auth.dto.GoogleLoginRequest;
import lk.eventora.backend.auth.dto.LoginRequest;
import lk.eventora.backend.auth.dto.RegisterRequest;
import lk.eventora.backend.auth.dto.TokenResponse;
import lk.eventora.backend.common.BadRequestException;
import lk.eventora.backend.common.ConflictException;
import lk.eventora.backend.common.RoleRequiredException;
import lk.eventora.backend.common.UnauthorizedException;
import lk.eventora.backend.users.Role;
import lk.eventora.backend.users.UserService;
import lk.eventora.backend.users.dto.UserResponse;
import lk.eventora.backend.users.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {

    /** BCrypt only reads the first 72 bytes. */
    private static final int MAX_PASSWORD_BYTES = 72;

    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final GoogleTokenVerifier googleTokenVerifier;

    public AuthResponse register(RegisterRequest request) {
        rejectAdmin(request.role());
        if (tooLong(request.password())) {
            throw new BadRequestException("Password is too long");
        }
        String phone = request.phone() == null || request.phone().isBlank() ? null : request.phone().trim();
        User user = userService.create(request.email(), phone,
                passwordEncoder.encode(request.password()), request.fullName().trim(), request.role());
        return tokens(user);
    }

    public AuthResponse login(LoginRequest request) {
        // one message for every failure, so the API does not reveal which emails exist
        User user = userService.findByEmail(request.email())
                .filter(User::isActive)
                .filter(u -> u.getPasswordHash() != null && !tooLong(request.password()))
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password"));
        return tokens(user);
    }

    /** Logs in with a Google ID token, creating the account the first time. */
    public AuthResponse google(GoogleLoginRequest request) {
        GoogleAccount google = googleTokenVerifier.verify(request.credential());
        User user = userService.findByGoogleSub(google.sub())
                .orElseGet(() -> createFromGoogle(google, request.role()));
        if (!user.isActive()) {
            throw new UnauthorizedException("This account is disabled");
        }
        return tokens(user);
    }

    private User createFromGoogle(GoogleAccount google, Role role) {
        // Not linked automatically: password sign-up does not verify emails, so the existing
        // account may have been made by someone who does not own this address.
        if (userService.findByEmail(google.email()).isPresent()) {
            throw new ConflictException(
                    "An account with this email already exists. Log in with your password.");
        }
        if (role == null) {
            throw new RoleRequiredException("Choose what kind of account you want");
        }
        rejectAdmin(role);
        return userService.createWithGoogle(google.email(), google.sub(), google.name(), role);
    }

    public TokenResponse refresh(String refreshToken) {
        User user = jwtService.parseRefreshToken(refreshToken)
                .map(userService::get)
                .filter(User::isActive)
                .orElseThrow(() -> new UnauthorizedException("Please log in again"));
        return new TokenResponse(jwtService.accessToken(user));
    }

    private static void rejectAdmin(Role role) {
        if (role == Role.ADMIN) {
            throw new BadRequestException("Admin accounts cannot be registered");
        }
    }

    private static boolean tooLong(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES;
    }

    private AuthResponse tokens(User user) {
        return new AuthResponse(jwtService.accessToken(user), jwtService.refreshToken(user),
                UserResponse.from(user));
    }
}
