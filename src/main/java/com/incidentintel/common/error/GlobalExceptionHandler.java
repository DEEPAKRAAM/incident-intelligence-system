package com.incidentintel.common.error;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * One place that turns exceptions into consistent JSON error responses (RFC 9457 problem+json).
 *
 * <p>Extending {@link ResponseEntityExceptionHandler} keeps Spring's built-in handling
 * (bad parameter types, validation failures, unknown URLs -> 400/404/...) and we add our own cases.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    /** Our own input checks (e.g. "from must be before to") -> 400 Bad Request. */
    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail handleBadInput(IllegalArgumentException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        problem.setTitle("Invalid request");
        problem.setProperty("code", "VALIDATION_ERROR");
        return problem;
    }
}
