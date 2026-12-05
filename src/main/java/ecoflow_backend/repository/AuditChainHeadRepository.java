package ecoflow_backend.repository;

import ecoflow_backend.model.AuditChainHead;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.util.Optional;

public interface AuditChainHeadRepository extends Repository<AuditChainHead, Integer> {

    @Modifying
    @Query(value = """
            insert into audit_chain_head (id, last_block_index, last_hash) values (1, -1, :genesisHash)
            on conflict (id) do nothing
            """, nativeQuery = true)
    void initialize(String genesisHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select head from AuditChainHead head where head.id = 1")
    AuditChainHead lockHead();

    Optional<AuditChainHead> findById(int id);
}
