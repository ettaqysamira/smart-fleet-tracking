package ma.emsi.smartfleet.fleet.event;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

/** Publication des événements métier de la flotte. */
@Component
public class FleetEventPublisher {

    public static final String EXCHANGE = "fleet.events";
    public static final String RK_VEHICLE_CREATED = "vehicle.created";
    public static final String RK_ASSIGNMENT_CHANGED = "assignment.changed";
    public static final String RK_VEHICLE_STATUS_CHANGED = "vehicle.status.changed";

    private final RabbitTemplate rabbit;

    public FleetEventPublisher(RabbitTemplate rabbit) {
        this.rabbit = rabbit;
    }

    public void vehicleCreated(FleetEvents.VehicleCreated event) {
        rabbit.convertAndSend(EXCHANGE, RK_VEHICLE_CREATED, event);
    }

    public void assignmentChanged(FleetEvents.AssignmentChanged event) {
        rabbit.convertAndSend(EXCHANGE, RK_ASSIGNMENT_CHANGED, event);
    }

    public void vehicleStatusChanged(FleetEvents.VehicleStatusChanged event) {
        rabbit.convertAndSend(EXCHANGE, RK_VEHICLE_STATUS_CHANGED, event);
    }
}