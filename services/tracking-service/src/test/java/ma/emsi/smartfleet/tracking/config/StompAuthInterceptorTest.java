package ma.emsi.smartfleet.tracking.config;

import org.junit.jupiter.api.Test;
import org.springframework.messaging.MessageHeaders;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Tests unitaires de l'intercepteur d'autorisation WebSocket/STOMP par entreprise. */
class StompAuthInterceptorTest {

    private final StompAuthInterceptor interceptor = new StompAuthInterceptor();

    @Test
    void connectAvecEntrepriseStockeLaSession() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        accessor.setNativeHeader("X-Company-Id", "1");
        accessor.setLeaveMutable(true);

        interceptor.preSend(accessor.getMessage(), null);

        assertThat(accessor.getSessionAttributes().get("companyId")).isEqualTo("1");
    }

    @Test
    void connectSansEntrepriseRefuse() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        accessor.setLeaveMutable(true);

        assertThatThrownBy(() -> interceptor.preSend(accessor.getMessage(), null))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void subscribeMemeEntrepriseAutorise() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setDestination("/topic/positions/1");
        accessor.setLeaveMutable(true);
        Map<String, Object> session = MessageHeaderAccessor.getSessionAttributes(accessor.getMessageHeaders());
        session.put("companyId", "1");

        interceptor.preSend(accessor.getMessage(), null);
    }

    @Test
    void subscribeAlertesMemeEntrepriseAutorise() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setDestination("/topic/alerts/1");
        accessor.setLeaveMutable(true);
        Map<String, Object> session = MessageHeaderAccessor.getSessionAttributes(accessor.getMessageHeaders());
        session.put("companyId", "1");

        interceptor.preSend(accessor.getMessage(), null);
    }

    @Test
    void subscribeAlertesAutreEntrepriseRefuse() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setDestination("/topic/alerts/2");
        accessor.setLeaveMutable(true);
        Map<String, Object> session = MessageHeaderAccessor.getSessionAttributes(accessor.getMessageHeaders());
        session.put("companyId", "1");

        assertThatThrownBy(() -> interceptor.preSend(accessor.getMessage(), null))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void subscribeAutreEntrepriseRefuse() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setDestination("/topic/positions/2");
        accessor.setLeaveMutable(true);
        Map<String, Object> session = MessageHeaderAccessor.getSessionAttributes(accessor.getMessageHeaders());
        session.put("companyId", "1");

        assertThatThrownBy(() -> interceptor.preSend(accessor.getMessage(), null))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void destinationInconnueRefuse() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setDestination("/app/positions");
        accessor.setLeaveMutable(true);
        Map<String, Object> session = MessageHeaderAccessor.getSessionAttributes(accessor.getMessageHeaders());
        session.put("companyId", "1");

        assertThatThrownBy(() -> interceptor.preSend(accessor.getMessage(), null))
                .isInstanceOf(AccessDeniedException.class);
    }
}