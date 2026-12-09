package ma.emsi.smartfleet.tracking.config;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Événements de tracking publiés vers les autres services (position.accepted, alert.created). */
@Configuration
public class RabbitConfig {

    public static final String TRACKING_EXCHANGE = "tracking.events";

    @Bean
    public TopicExchange trackingExchange() {
        return new TopicExchange(TRACKING_EXCHANGE, true, false);
    }
}