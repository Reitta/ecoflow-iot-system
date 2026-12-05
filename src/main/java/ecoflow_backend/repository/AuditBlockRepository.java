package ecoflow_backend.repository;

import ecoflow_backend.model.AuditBlock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.util.List;

public interface AuditBlockRepository extends Repository<AuditBlock, Long> {

    @Modifying
    @Query(value = """
            insert into audit_blocks (block_index, alert_id, previous_hash, block_hash)
            values (:blockIndex, :alertId, :previousHash, :blockHash)
            """, nativeQuery = true)
    void append(long blockIndex, long alertId, String previousHash, String blockHash);

    @Query("select block from AuditBlock block join fetch block.alert order by block.blockIndex")
    List<AuditBlock> findChain();
}
