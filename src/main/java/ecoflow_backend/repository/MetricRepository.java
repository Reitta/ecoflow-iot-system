package ecoflow_backend.repository;

import ecoflow_backend.model.Metric;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface MetricRepository extends JpaRepository<Metric, Long> {
    List<Metric> findByDeviceId(String deviceId);
    List<Metric> findByDeviceIdOrderByTimestampAsc(String deviceId);
    List<Metric> findByDeviceIdAndTimestampBetweenOrderByTimestampAsc(
            String deviceId,
            LocalDateTime start,
            LocalDateTime end
    );
}