package ecoflow_backend.dto;

import java.time.LocalDateTime;
import java.util.List;

public record AuditChainDTO(List<Block> blocks, boolean valid) {

    public record Block(long blockIndex, LocalDateTime timestamp, long alertId, String deviceId,
                        String detail, double measuredPower, double thresholdPower,
                        String previousHash, String blockHash) {
    }
}
