package lk.eventora.backend.common;

import org.springframework.http.HttpStatus;

public class RoleRequiredException extends ApiException {

    public RoleRequiredException(String message) {
        super(HttpStatus.CONFLICT, "ROLE_REQUIRED", message);
    }
}
