package ma.emsi.smartfleet.fleet.web;

import ma.emsi.smartfleet.fleet.service.DriverService;
import ma.emsi.smartfleet.fleet.web.dto.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/fleet/drivers")
@Validated
public class DriverController {

    private final DriverService service;

    public DriverController(DriverService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<List<DriverResponse>> list() {
        return ResponseEntity.ok(service.list());
    }

    @GetMapping("/{id}")
    public ResponseEntity<DriverResponse> get(@PathVariable("id") Long id) {
        return ResponseEntity.ok(service.get(id));
    }

    @PostMapping
    public ResponseEntity<DriverResponse> create(@RequestBody @Validated DriverRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(req));
    }

    @PutMapping("/{id}")
    public ResponseEntity<DriverResponse> update(@PathVariable("id") Long id,
                                                 @RequestBody @Validated DriverRequest req) {
        return ResponseEntity.ok(service.update(id, req));
    }

    @GetMapping("/{id}/licenses")
    public ResponseEntity<List<LicenseResponse>> licenses(@PathVariable("id") Long id) {
        return ResponseEntity.ok(service.licenses(id));
    }

    @PostMapping("/{id}/licenses")
    public ResponseEntity<LicenseResponse> addLicense(@PathVariable("id") Long id,
                                                      @RequestBody @Validated LicenseRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.addLicense(id, req));
    }
}
