package ma.emsi.smartfleet.fleet.config;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    @Bean
    public TopicExchange fleetExchange() {
        return new TopicExchange("fleet.events", true, false);
    }
}