package lk.eventora.backend.auth;

import java.nio.charset.StandardCharsets;
import lk.eventora.backend.auth.dto.AuthResponse;
import lk.eventora.backend.auth.dto.LoginRequest;
import lk.eventora.backend.auth.dto.RegisterRequest;
import lk.eventora.backend.auth.dto.TokenResponse;
import lk.eventora.backend.common.BadRequestException;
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

    public AuthResponse register(RegisterRequest request) {
        if (request.role() == Role.ADMIN) {
            throw new BadRequestException("Admin accounts cannot be registered");
        }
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
                .filter(u -> !tooLong(request.password()))
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password"));
        return tokens(user);
    }

    public TokenResponse refresh(String refreshToken) {
        User user = jwtService.parseRefreshToken(refreshToken)
                .map(userService::get)
                .filter(User::isActive)
                .orElseThrow(() -> new UnauthorizedException("Please log in again"));
        return new TokenResponse(jwtService.accessToken(user));
    }

    private static boolean tooLong(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES;
    }

    private AuthResponse tokens(User user) {
        return new AuthResponse(jwtService.accessToken(user), jwtService.refreshToken(user),
                UserResponse.from(user));
    }
}
