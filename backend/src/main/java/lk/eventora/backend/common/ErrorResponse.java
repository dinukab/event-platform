package lk.eventora.backend.common;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.OffsetDateTime;
import java.util.Map;
import org.springframework.http.HttpStatus;

/** The single error format of the API (spec section 14). */
public record ErrorResponse(
        OffsetDateTime timestamp,
        int status,
        String error,
        String message,
        String path,
        @JsonInclude(JsonInclude.Include.NON_NULL) Map<String, String> fieldErrors) {

    public static ErrorResponse of(HttpStatus status, String error, String message, String path) {
        return new ErrorResponse(OffsetDateTime.now(), status.value(), error, message, path, null);
    }
}
