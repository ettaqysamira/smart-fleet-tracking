package ma.emsi.smartfleet.fleet.service;

/** Conflit métier (HTTP 409) : RG1 (double affectation), RG2 (maintenance), doublon. */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}