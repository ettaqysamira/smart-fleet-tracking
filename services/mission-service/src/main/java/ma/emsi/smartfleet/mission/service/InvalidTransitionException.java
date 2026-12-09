package ma.emsi.smartfleet.mission.service;

/** Transition d'état interdite par la machine à états (HTTP 409). */
public class InvalidTransitionException extends RuntimeException {
    public InvalidTransitionException(String message) {
        super(message);
    }
}
