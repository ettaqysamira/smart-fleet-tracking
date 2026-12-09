package ma.emsi.smartfleet.tracking.exception;

/** Ressource introuvable → 404. */
public class NotFoundException extends IllegalArgumentException {

    public NotFoundException(String message) {
        super(message);
    }
}