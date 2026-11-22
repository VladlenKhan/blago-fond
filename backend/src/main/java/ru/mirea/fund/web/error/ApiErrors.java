package ru.mirea.fund.web.error;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import ru.mirea.fund.web.filter.CorrelationFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Component
public class ApiErrors {
    private final ObjectMapper mapper;

    public ApiErrors(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public record Body(Instant timestamp, int status, String error, String message, String path,
                       UUID correlationId, Map<String, String> fields) {}

    public static Body body(HttpStatus status, String message, HttpServletRequest request, Map<String, String> fields) {
        return new Body(Instant.now(), status.value(), status.name(), message, request.getRequestURI(),
                (UUID) request.getAttribute(CorrelationFilter.ATTRIBUTE), fields);
    }

    public void write(HttpServletRequest request, HttpServletResponse response, HttpStatus status,
                      String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        mapper.writeValue(response.getOutputStream(), body(status, message, request, Map.of()));
    }
}
