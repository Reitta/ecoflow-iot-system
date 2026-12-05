package ecoflow_backend.service;

import ecoflow_backend.dto.DeviceRequestDTO;
import ecoflow_backend.model.Device;
import ecoflow_backend.repository.DeviceRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class DeviceService {

    private final DeviceRepository repository;

    public DeviceService(DeviceRepository repository) {
        this.repository = repository;
    }

    public List<Device> list() {
        return repository.findAllByOrderByDeviceIdAsc();
    }

    public Device register(DeviceRequestDTO request) {
        // El identificador debe coincidir exactamente con Metric.deviceId.
        Device device = new Device(request.deviceId(), request.name().strip(), request.sector().strip(),
                !Boolean.FALSE.equals(request.active()));
        try {
            return repository.saveAndFlush(device);
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El dispositivo ya está registrado", ex);
        }
    }

    @Transactional
    public Device updateStatus(long id, boolean active) {
        Device device = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Dispositivo no encontrado"));
        device.setActive(active);
        return device;
    }
}
