package ma.emsi.smartfleet.fleet.web;

import ma.emsi.smartfleet.fleet.service.DeviceService;
import ma.emsi.smartfleet.fleet.web.dto.DeviceRequest;
import ma.emsi.smartfleet.fleet.web.dto.DeviceResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/fleet/devices")
@Validated
public class DeviceController {

    private final DeviceService service;

    public DeviceController(DeviceService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<List<DeviceResponse>> list() {
        return ResponseEntity.ok(service.list());
    }

    @PostMapping
    public ResponseEntity<DeviceResponse> create(@RequestBody @Validated DeviceRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(req));
    }

    @PostMapping("/{id}/attach")
    public ResponseEntity<DeviceResponse> attach(@PathVariable("id") Long id, @RequestParam("vehicleId") Long vehicleId) {
        return ResponseEntity.ok(service.attach(id, vehicleId));
    }
}
