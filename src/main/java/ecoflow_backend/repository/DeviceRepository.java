package ecoflow_backend.repository;

import ecoflow_backend.model.Device;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DeviceRepository extends JpaRepository<Device, Long> {
    List<Device> findAllByOrderByDeviceIdAsc();
}
