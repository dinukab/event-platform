package lk.eventora.backend.auth;

import java.util.Set;
import lk.eventora.backend.users.Role;

/** The logged-in user, taken from the access token. Inject with {@code @AuthenticationPrincipal}. */
public record AuthUser(Long id, Set<Role> roles) {
}
