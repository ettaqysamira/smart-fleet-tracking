package ma.emsi.smartfleet.mission.web;

import ma.emsi.smartfleet.mission.security.AuthContext;
import ma.emsi.smartfleet.mission.service.MissionService;
import ma.emsi.smartfleet.mission.web.dto.ShipmentResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** API des expéditions (collecte et livraison). */
@RestController
@RequestMapping("/api/v1/shipments")
public class ShipmentController {

    private final MissionService missionService;

    public ShipmentController(MissionService missionService) {
        this.missionService = missionService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ShipmentResponse create(@RequestBody MissionService.CreateShipmentRequest request) {
        AuthContext.requireAdminOrDispatcher();
        return missionService.createShipment(request);
    }

    @PostMapping("/{id}/cancel")
    public ShipmentResponse cancel(@PathVariable Long id) {
        AuthContext.requireAdminOrDispatcher();
        return missionService.cancelShipment(id);
    }
}
