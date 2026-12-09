package ma.emsi.smartfleet.auth;

/** Erreur d'authentification (traduite en HTTP 401 par le gestionnaire global). */
public class UnauthorizedException extends RuntimeException {
    public UnauthorizedException(String message) {
        super(message);
    }
}