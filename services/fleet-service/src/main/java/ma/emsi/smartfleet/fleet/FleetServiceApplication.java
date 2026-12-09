package ma.emsi.smartfleet.fleet;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Fleet Service — véhicules, profils, conducteurs, affectations, dispositifs. */
@SpringBootApplication
public class FleetServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(FleetServiceApplication.class, args);
    }
}