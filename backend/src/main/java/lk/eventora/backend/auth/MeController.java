package lk.eventora.backend.auth;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lk.eventora.backend.users.UserService;
import lk.eventora.backend.users.dto.UserResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Auth")
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
class MeController {

    private final UserService userService;

    @Operation(summary = "Current user and roles")
    @GetMapping("/me")
    UserResponse me(@AuthenticationPrincipal AuthUser user) {
        return UserResponse.from(userService.get(user.id()));
    }
}
