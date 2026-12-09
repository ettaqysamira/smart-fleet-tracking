package ma.emsi.smartfleet.mission.client;

public class ExternalServiceUnavailableException extends RuntimeException {
    public ExternalServiceUnavailableException(String service, String detail) {
        super("Service externe indisponible : " + service + " — " + detail);
    }
}
