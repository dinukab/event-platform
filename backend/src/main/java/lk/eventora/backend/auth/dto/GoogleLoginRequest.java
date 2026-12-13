package lk.eventora.backend.auth.dto;

import jakarta.validation.constraints.NotBlank;
import lk.eventora.backend.users.Role;

/** {@code role} is only used when this Google account is new. */
public record GoogleLoginRequest(@NotBlank String credential, Role role) {
}
