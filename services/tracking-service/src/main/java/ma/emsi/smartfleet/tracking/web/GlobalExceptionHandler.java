package ma.emsi.smartfleet.tracking.web;

import ma.emsi.smartfleet.tracking.exception.InvalidPositionException;
import ma.emsi.smartfleet.tracking.exception.NotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.net.URI;

/** Gestion uniforme des erreurs (RFC 7807 ProblemDetail). */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(InvalidPositionException.class)
    public ResponseEntity<ProblemDetail> invalid(InvalidPositionException ex) {
        return problem(HttpStatus.BAD_REQUEST, URI.create("/api/v1/tracking/positions"), ex.getMessage());
    }

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<ProblemDetail> notFound(NotFoundException ex) {
        return problem(HttpStatus.NOT_FOUND, URI.create("/api/v1/tracking"), ex.getMessage());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> forbidden(AccessDeniedException ex) {
        return problem(HttpStatus.FORBIDDEN, URI.create("/api/v1/tracking"), ex.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ProblemDetail> unauthorized(IllegalStateException ex) {
        return problem(HttpStatus.UNAUTHORIZED, URI.create("/api/v1/tracking"), ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> invalidArgs(MethodArgumentNotValidException ex) {
        return problem(HttpStatus.BAD_REQUEST, URI.create("/api/v1/tracking"),
                "Requête invalide : " + ex.getBindingResult().getAllErrors().get(0).getDefaultMessage());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> internal(Exception ex) {
        log.error("Erreur non gérée dans l'API Tracking", ex);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, URI.create("/api/v1/tracking"), "Erreur interne");
    }

    private ResponseEntity<ProblemDetail> problem(HttpStatus status, URI type, String title) {
        ProblemDetail pd = ProblemDetail.forStatus(status);
        pd.setType(type);
        pd.setTitle(title);
        return ResponseEntity.status(status).body(pd);
    }
}
