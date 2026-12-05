package ecoflow_backend.controller;

import ecoflow_backend.dto.DeviceRequestDTO;
import ecoflow_backend.dto.DeviceStatusDTO;
import ecoflow_backend.model.Device;
import ecoflow_backend.service.DeviceService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static ecoflow_backend.config.OpenApiConfig.METRICS_API_KEY_SCHEME;

@RestController
@RequestMapping("/api/devices")
public class DeviceController {

    private final DeviceService service;

    public DeviceController(DeviceService service) {
        this.service = service;
    }

    @GetMapping
    public List<Device> list() {
        return service.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @SecurityRequirement(name = METRICS_API_KEY_SCHEME)
    public Device register(@Valid @RequestBody DeviceRequestDTO request) {
        return service.register(request);
    }

    @PatchMapping("/{id}/status")
    @SecurityRequirement(name = METRICS_API_KEY_SCHEME)
    public Device updateStatus(@PathVariable long id, @Valid @RequestBody DeviceStatusDTO request) {
        return service.updateStatus(id, request.active());
    }
}
