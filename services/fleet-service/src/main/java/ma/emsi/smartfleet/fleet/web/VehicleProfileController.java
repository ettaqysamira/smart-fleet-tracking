package ma.emsi.smartfleet.fleet.web;

import ma.emsi.smartfleet.fleet.service.VehicleProfileService;
import ma.emsi.smartfleet.fleet.web.dto.VehicleProfileRequest;
import ma.emsi.smartfleet.fleet.web.dto.VehicleProfileResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/fleet/profiles")
@Validated
public class VehicleProfileController {

    private final VehicleProfileService service;

    public VehicleProfileController(VehicleProfileService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<List<VehicleProfileResponse>> list() {
        return ResponseEntity.ok(service.list());
    }

    @GetMapping("/{id}")
    public ResponseEntity<VehicleProfileResponse> get(@PathVariable("id") Long id) {
        return ResponseEntity.ok(service.get(id));
    }

    @PostMapping
    public ResponseEntity<VehicleProfileResponse> create(@RequestBody @Validated VehicleProfileRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(req));
    }

    @PutMapping("/{id}")
    public ResponseEntity<VehicleProfileResponse> update(@PathVariable("id") Long id,
                                                         @RequestBody @Validated VehicleProfileRequest req) {
        return ResponseEntity.ok(service.update(id, req));
    }
}
