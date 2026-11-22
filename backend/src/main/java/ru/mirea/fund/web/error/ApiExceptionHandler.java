package ru.mirea.fund.web.error;

import jakarta.persistence.OptimisticLockException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.*;
import org.springframework.validation.BindException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {
    private static final Logger LOG = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ApiErrors.Body> apiError(ApiException ex, HttpServletRequest request) {
        return respond(ex.status(), ex.getMessage(), request);
    }

    @ExceptionHandler({OptimisticLockingFailureException.class, OptimisticLockException.class})
    ResponseEntity<ApiErrors.Body> optimistic(HttpServletRequest request) {
        return respond(HttpStatus.CONFLICT, "Запись уже изменена. Обновите данные.", request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiErrors.Body> constraint(HttpServletRequest request) {
        return respond(HttpStatus.CONFLICT, "Изменение нарушает уникальность или связь записей.", request);
    }

    @ExceptionHandler(org.springframework.security.access.AccessDeniedException.class)
    ResponseEntity<ApiErrors.Body> forbidden(HttpServletRequest request) {
        return respond(HttpStatus.FORBIDDEN, "Недостаточно прав", request);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiErrors.Body> unexpected(Exception ex, HttpServletRequest request) {
        LOG.error("Unexpected request error, correlationId={}", request.getAttribute(
                ru.mirea.fund.web.filter.CorrelationFilter.ATTRIBUTE), ex);
        return respond(HttpStatus.INTERNAL_SERVER_ERROR, "Внутренняя ошибка сервера", request);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
                                                            HttpStatusCode statusCode, WebRequest request) {
        HttpStatus status = HttpStatus.valueOf(statusCode.value());
        Map<String, String> fields = new LinkedHashMap<>();
        if (ex instanceof BindException binding) {
            binding.getFieldErrors().forEach(error -> fields.putIfAbsent(error.getField(), error.getDefaultMessage()));
        }
        String message = switch (status) {
            case BAD_REQUEST -> "Проверьте формат и значения входных данных";
            case PAYLOAD_TOO_LARGE -> "Размер файла превышает лимит";
            case NOT_FOUND -> "Запрошенный ресурс не найден";
            default -> status.getReasonPhrase();
        };
        return new ResponseEntity<>(ApiErrors.body(status, message,
                ((ServletWebRequest) request).getRequest(), fields), headers, status);
    }

    private ResponseEntity<ApiErrors.Body> respond(HttpStatus status, String message, HttpServletRequest request) {
        return ResponseEntity.status(status).body(ApiErrors.body(status, message, request, Map.of()));
    }
}
