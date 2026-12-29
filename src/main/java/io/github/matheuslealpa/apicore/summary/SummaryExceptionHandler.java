package io.github.matheuslealpa.apicore.summary;

import io.github.matheuslealpa.apicore.web.ProblemDetails;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Responds 400 to invalid summary fields. Runs before the global handler, which catches {@code Exception}.
 */
@RestControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE - 1)
public class SummaryExceptionHandler {

    @ExceptionHandler(InvalidSummaryException.class)
    public ProblemDetail handleSummary(InvalidSummaryException exception) {
        ProblemDetail problem = ProblemDetails.of(HttpStatus.BAD_REQUEST, exception.getMessage());
        problem.setProperty("property", exception.getProperty());
        return problem;
    }
}
