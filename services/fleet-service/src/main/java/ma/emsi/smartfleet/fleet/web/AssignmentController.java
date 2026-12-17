package ma.emsi.smartfleet.fleet.web;

import ma.emsi.smartfleet.fleet.service.AssignmentService;
import ma.emsi.smartfleet.fleet.web.dto.AssignmentRequest;
import ma.emsi.smartfleet.fleet.web.dto.AssignmentResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/fleet/assignments")
@Validated
public class AssignmentController {

    private final AssignmentService service;

    public AssignmentController(AssignmentService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<List<AssignmentResponse>> list(@RequestParam("driverId") Long driverId) {
        return ResponseEntity.ok(service.list(driverId));
    }

    @PostMapping
    public ResponseEntity<AssignmentResponse> assign(@RequestBody @Validated AssignmentRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.assign(req));
    }

    @PostMapping("/{id}/end")
    public ResponseEntity<AssignmentResponse> end(@PathVariable("id") Long id) {
        return ResponseEntity.ok(service.end(id));
    }
}
