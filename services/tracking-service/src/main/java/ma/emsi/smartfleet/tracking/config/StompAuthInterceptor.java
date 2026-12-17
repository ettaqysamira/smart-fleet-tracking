package ma.emsi.smartfleet.tracking.config;

import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;

/**
 * Autorisation des abonnements WebSocket/STOMP par entreprise :
 * - CONNECT : stocke X-Company-Id (posé par la Gateway depuis le JWT) dans la session.
 * - SUBSCRIBE : la destination /topic/positions/{companyId} doit correspondre à l'entreprise
 *   authentifiée, sinon l'abonnement est refusé (ERROR frame).
 */
public class StompAuthInterceptor implements ChannelInterceptor {

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null) {
            return message;
        }
        switch (accessor.getCommand()) {
            case CONNECT -> {
                String companyId = accessor.getFirstNativeHeader("X-Company-Id");
                if (companyId == null || companyId.isBlank()) {
                    throw new AccessDeniedException("Connexion WebSocket refusée : entreprise manquante");
                }
                accessor.getSessionAttributes().put("companyId", companyId);
            }
            case SUBSCRIBE -> {
                String sessionCompany = (String) accessor.getSessionAttributes().get("companyId");
                String destination = accessor.getDestination();
                if (sessionCompany == null || !isAuthorized(destination, sessionCompany)) {
                    throw new AccessDeniedException("Abonnement WebSocket non autorisé pour cette entreprise");
                }
            }
            default -> {
            }
        }
        return message;
    }

    private boolean isAuthorized(String destination, String companyId) {
        if (destination == null) {
            return false;
        }
        String prefix = null;
        if (destination.startsWith("/topic/positions/")) {
            prefix = "/topic/positions/";
        } else if (destination.startsWith("/topic/alerts/")) {
            prefix = "/topic/alerts/";
        } else {
            return false;
        }
        String tail = destination.substring(prefix.length());
        String subCompany = tail.split("/")[0];
        return companyId.equals(subCompany);
    }
}