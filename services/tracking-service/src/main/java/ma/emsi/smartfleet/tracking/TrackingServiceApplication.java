package ma.emsi.smartfleet.tracking;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Tracking Service — ingestion des positions GPS (PostGIS), segmentation trajets/arrêts,
 * geofencing, alertes et diffusion WebSocket/STOMP par entreprise.
 */
@SpringBootApplication
@EnableScheduling
public class TrackingServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(TrackingServiceApplication.class, args);
    }
}