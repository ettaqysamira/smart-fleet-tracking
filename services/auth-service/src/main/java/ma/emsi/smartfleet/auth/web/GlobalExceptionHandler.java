package ma.emsi.smartfleet.auth.web;

import ma.emsi.smartfleet.auth.UnauthorizedException;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.net.URI;

/** Gestion uniforme des erreurs (RFC 7807 ProblemDetail). */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(UnauthorizedException.class)
    public ResponseEntity<ProblemDetail> unauthorized(UnauthorizedException ex) {
        return detail(401, URI.create("/api/v1/auth/login"), ex.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ProblemDetail> badRequest(IllegalArgumentException ex) {
        return detail(400, URI.create("/api/v1/users"), ex.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> internal(Exception ex) {
        return detail(500, URI.create("/api/v1"), "Erreur interne");
    }

    private ResponseEntity<ProblemDetail> detail(int status, URI type, String title) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(status), title);
        pd.setType(type);
        pd.setTitle(title);
        return ResponseEntity.status(status).body(pd);
    }
}
