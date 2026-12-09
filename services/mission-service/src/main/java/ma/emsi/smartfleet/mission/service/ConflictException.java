package ma.emsi.smartfleet.mission.service;

/** Conflit métier (HTTP 409). */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}
