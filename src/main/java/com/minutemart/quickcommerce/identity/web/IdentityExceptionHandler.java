package com.minutemart.quickcommerce.identity.web;

import com.minutemart.quickcommerce.identity.api.IdentityApiException;
import com.minutemart.quickcommerce.identity.domain.IdentityError;
import com.minutemart.quickcommerce.identity.domain.IdentityException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.Map;

@RestControllerAdvice(basePackageClasses = IdentityController.class)
public class IdentityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(IdentityExceptionHandler.class);

    @ExceptionHandler(IdentityException.class)
    ProblemDetail handleIdentityException(IdentityException exception, HttpServletRequest request) {
        IdentityError error = exception.error();
        return IdentityHttpResponses.problem(
                statusFor(error), error.name(), titleFor(error), detailFor(error), request);
    }

    @ExceptionHandler(IdentityApiException.class)
    ProblemDetail handleIdentityApiException(IdentityApiException exception, HttpServletRequest request) {
        IdentityError error = identityError(exception.code());
        if (error == null) {
            log.warn("Unknown identity API error code: {}", exception.code());
            return IdentityHttpResponses.problem(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "AUTH_INTERNAL_ERROR",
                    "Authentication service error",
                    "The request could not be completed.",
                    request
            );
        }
        return IdentityHttpResponses.problem(
                statusFor(error), error.name(), titleFor(error), detailFor(error), request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail handleValidation(MethodArgumentNotValidException exception, HttpServletRequest request) {
        ProblemDetail problem = IdentityHttpResponses.problem(
                HttpStatus.BAD_REQUEST,
                "AUTH_INVALID_REQUEST",
                "Invalid request",
                "One or more request fields are invalid.",
                request
        );
        problem.setProperty("errors", exception.getBindingResult().getFieldErrors().stream()
                .map(error -> Map.of(
                        "field", error.getField(),
                        "message", error.getDefaultMessage() == null ? "Invalid value" : error.getDefaultMessage()))
                .toList());
        return problem;
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ProblemDetail handleUnreadableMessage(HttpMessageNotReadableException exception, HttpServletRequest request) {
        return IdentityHttpResponses.problem(
                HttpStatus.BAD_REQUEST,
                "AUTH_INVALID_REQUEST",
                "Invalid request",
                "The request body is malformed or contains an invalid value.",
                request
        );
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ProblemDetail handleTypeMismatch(MethodArgumentTypeMismatchException exception, HttpServletRequest request) {
        return IdentityHttpResponses.problem(
                HttpStatus.BAD_REQUEST,
                "AUTH_INVALID_REQUEST",
                "Invalid request",
                "One or more request parameters are invalid.",
                request
        );
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail handleIllegalArgument(IllegalArgumentException exception, HttpServletRequest request) {
        return IdentityHttpResponses.problem(
                HttpStatus.BAD_REQUEST,
                "AUTH_INVALID_REQUEST",
                "Invalid request",
                "One or more request values are invalid.",
                request
        );
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail handleDataIntegrity(DataIntegrityViolationException exception, HttpServletRequest request) {
        return IdentityHttpResponses.problem(
                HttpStatus.CONFLICT,
                "AUTH_CONFLICT",
                "Identity request conflict",
                "The request conflicts with the current identity state.",
                request
        );
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    ProblemDetail handleOptimisticLock(OptimisticLockingFailureException exception, HttpServletRequest request) {
        return IdentityHttpResponses.problem(
                HttpStatus.CONFLICT,
                "AUTH_CONCURRENT_MODIFICATION",
                "Identity request conflict",
                "The identity was modified concurrently. Retry the request.",
                request
        );
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail handleUnexpectedException(Exception exception, HttpServletRequest request) {
        log.error("Unhandled identity request failure [traceId={}]",
                IdentityHttpResponses.traceId(request), exception);
        return IdentityHttpResponses.problem(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "AUTH_INTERNAL_ERROR",
                "Authentication service error",
                "The request could not be completed.",
                request
        );
    }

    private static IdentityError identityError(String code) {
        try {
            return IdentityError.valueOf(code);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private HttpStatus statusFor(IdentityError error) {
        return switch (error) {
            case IDENTITY_BLOCKED, IDENTITY_DELETED, IDENTITY_LOCKED, INVALID_CREDENTIALS,
                    SESSION_INVALID, REFRESH_TOKEN_INVALID -> HttpStatus.UNAUTHORIZED;
            case ROLE_NOT_ACTIVE, ROLE_SELECTION_REQUIRED -> HttpStatus.FORBIDDEN;
            case IDENTITY_NOT_FOUND, OTP_CHALLENGE_NOT_FOUND, INVITATION_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case OTP_RESEND_TOO_SOON -> HttpStatus.TOO_MANY_REQUESTS;
            case ROLE_ALREADY_ASSIGNED, OTP_ATTEMPTS_EXCEEDED, INVITATION_ALREADY_ACCEPTED -> HttpStatus.CONFLICT;
            default -> HttpStatus.BAD_REQUEST;
        };
    }

    private String titleFor(IdentityError error) {
        return switch (error) {
            case IDENTITY_LOCKED -> "Identity locked";
            case INVALID_CREDENTIALS, SESSION_INVALID, REFRESH_TOKEN_INVALID -> "Authentication failed";
            case ROLE_NOT_ACTIVE, ROLE_SELECTION_REQUIRED -> "Authorization failed";
            case OTP_RESEND_TOO_SOON -> "OTP request rate limited";
            default -> "Identity request failed";
        };
    }

    private String detailFor(IdentityError error) {
        return switch (error) {
            case INVALID_PHONE_NUMBER -> "The phone number must use E.164 format.";
            case OTP_EXPIRED -> "The OTP has expired.";
            case OTP_INVALID -> "The OTP is invalid.";
            case OTP_ATTEMPTS_EXCEEDED -> "The OTP verification limit has been exceeded.";
            case OTP_RESEND_TOO_SOON -> "Please wait before requesting another OTP.";
            case ROLE_NOT_ACTIVE -> "The requested role is not active for this identity.";
            case ROLE_SELECTION_REQUIRED -> "Select one active role and scope.";
            case IDENTITY_BLOCKED, IDENTITY_DELETED -> "The identity cannot authenticate.";
            case IDENTITY_LOCKED -> "Too many failed sign-in attempts. Try again later.";
            default -> "The identity request could not be completed.";
        };
    }
}
