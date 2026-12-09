package ma.emsi.smartfleet.mission.web;

import ma.emsi.smartfleet.mission.service.ConflictException;
import ma.emsi.smartfleet.mission.service.InvalidTransitionException;
import ma.emsi.smartfleet.mission.service.NotFoundException;
import ma.emsi.smartfleet.mission.client.ExternalServiceUnavailableException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.RestClientException;

/** Gestion uniforme des erreurs (RFC 7807). */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<ProblemDetail> notFound(NotFoundException ex) {
        return problem(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler({ConflictException.class, InvalidTransitionException.class})
    public ResponseEntity<ProblemDetail> conflict(RuntimeException ex) {
        return problem(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler({IllegalArgumentException.class, MethodArgumentNotValidException.class})
    public ResponseEntity<ProblemDetail> badRequest(Exception ex) {
        return problem(HttpStatus.BAD_REQUEST, "Requête invalide");
    }

    /** Un chauffeur non assigné (ou un rôle insuffisant) reçoit un 403 explicite. */
    @ExceptionHandler({IllegalStateException.class, AccessDeniedException.class})
    public ResponseEntity<ProblemDetail> forbidden(RuntimeException ex) {
        return problem(HttpStatus.FORBIDDEN, ex.getMessage());
    }

    @ExceptionHandler({ExternalServiceUnavailableException.class, RestClientException.class})
    public ResponseEntity<ProblemDetail> unavailable(Exception ex) {
        return problem(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> internal(Exception ex) {
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "Erreur interne");
    }

    private ResponseEntity<ProblemDetail> problem(HttpStatus status, String title) {
        ProblemDetail pd = ProblemDetail.forStatus(status);
        pd.setTitle(title);
        pd.setDetail(title);
        return ResponseEntity.status(status).body(pd);
    }
}
