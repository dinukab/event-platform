package lk.eventora.backend.users.dto;

import java.util.Set;
import lk.eventora.backend.users.Role;
import lk.eventora.backend.users.entity.User;

public record UserResponse(Long id, String fullName, String email, String phone, Set<Role> roles) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getFullName(), user.getEmail(), user.getPhone(),
                Set.copyOf(user.getRoles()));
    }
}
