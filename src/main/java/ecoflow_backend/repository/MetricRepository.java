package ecoflow_backend.repository;

import ecoflow_backend.dto.MetricChartsDTO.Reading;
import ecoflow_backend.dto.MetricChartsDTO.SectorPower;
import ecoflow_backend.model.Metric;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface MetricRepository extends JpaRepository<Metric, Long> {
    @Query("""
            select m from Metric m left join Device d on d.deviceId = m.deviceId
            where (:deviceId is null or m.deviceId = :deviceId)
              and (:sector is null or coalesce(d.sector, 'Sin sector') = :sector)
            order by m.deviceId, m.timestamp, m.id
            """)
    List<Metric> findForCostSummary(@Param("deviceId") String deviceId, @Param("sector") String sector);

    @Query("""
            select new ecoflow_backend.dto.MetricChartsDTO$Reading(m.timestamp, m.deviceId, m.power / 1000.0)
            from Metric m left join Device d on d.deviceId = m.deviceId
            where (:deviceId is null or m.deviceId = :deviceId)
              and (:sector is null or coalesce(d.sector, 'Sin sector') = :sector)
            order by m.timestamp desc, m.id desc
            """)
    List<Reading> findRecentChartReadings(@Param("deviceId") String deviceId, @Param("sector") String sector, Limit limit);

    @Query("""
            select new ecoflow_backend.dto.MetricChartsDTO$SectorPower(coalesce(d.sector, 'Sin sector'), sum(m.power) / 1000.0)
            from Metric m left join Device d on d.deviceId = m.deviceId
            where (:deviceId is null or m.deviceId = :deviceId)
              and (:sector is null or coalesce(d.sector, 'Sin sector') = :sector)
              and not exists (
                  select 1 from Metric newer
                  where newer.deviceId = m.deviceId
                    and (newer.timestamp > m.timestamp or (newer.timestamp = m.timestamp and newer.id > m.id))
              )
            group by coalesce(d.sector, 'Sin sector')
            order by coalesce(d.sector, 'Sin sector')
            """)
    List<SectorPower> findChartPowerBySector(@Param("deviceId") String deviceId, @Param("sector") String sector);

    List<Metric> findByDeviceId(String deviceId);
    List<Metric> findByDeviceIdOrderByTimestampAsc(String deviceId);
    List<Metric> findByDeviceIdAndTimestampBetweenOrderByTimestampAsc(
            String deviceId,
            LocalDateTime start,
            LocalDateTime end
    );
}
