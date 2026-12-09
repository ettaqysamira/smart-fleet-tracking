package ma.emsi.smartfleet.mission.event;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

/** Publication des événements métier de mission (RabbitMQ). */
@Component
public class MissionEventPublisher {

    public static final String EXCHANGE = "mission.events";
    public static final String RK_MISSION_STATUS_CHANGED = "mission.status.changed";
    public static final String RK_MISSION_ASSIGNED = "mission.assigned";
    public static final String RK_MISSION_PROOF_UPLOADED = "mission.proof.uploaded";
    public static final String RK_MISSION_ROUTE_UPDATED = "mission.route.updated";

    private final RabbitTemplate rabbit;

    public MissionEventPublisher(RabbitTemplate rabbit) {
        this.rabbit = rabbit;
    }

    public void missionStatusChanged(MissionEvents.MissionStatusChanged event) {
        rabbit.convertAndSend(EXCHANGE, RK_MISSION_STATUS_CHANGED, event);
    }

    public void missionAssigned(MissionEvents.MissionAssigned event) {
        rabbit.convertAndSend(EXCHANGE, RK_MISSION_ASSIGNED, event);
    }

    public void missionProofUploaded(MissionEvents.MissionProofUploaded event) {
        rabbit.convertAndSend(EXCHANGE, RK_MISSION_PROOF_UPLOADED, event);
    }

    public void missionRouteUpdated(MissionEvents.MissionRouteUpdated event) {
        rabbit.convertAndSend(EXCHANGE, RK_MISSION_ROUTE_UPDATED, event);
    }
}
