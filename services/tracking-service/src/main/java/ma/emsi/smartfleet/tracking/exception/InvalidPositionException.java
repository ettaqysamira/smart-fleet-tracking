package ma.emsi.smartfleet.tracking.exception;

/** Position structurellement invalide (champ manquant ou hors bornes) → 400. */
public class InvalidPositionException extends IllegalArgumentException {

    public InvalidPositionException(String message) {
        super(message);
    }
}