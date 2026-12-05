package ecoflow_backend.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;

@Getter
@Entity
@Table(name = "audit_chain_head")
public class AuditChainHead {

    @Id
    private int id;

    @Column(nullable = false)
    private long lastBlockIndex;

    @Column(nullable = false, length = 64)
    private String lastHash;

    public void advanceTo(long blockIndex, String blockHash) {
        lastBlockIndex = blockIndex;
        lastHash = blockHash;
    }
}
