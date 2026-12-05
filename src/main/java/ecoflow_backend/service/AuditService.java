package ecoflow_backend.service;

import ecoflow_backend.dto.AuditChainDTO;
import ecoflow_backend.model.Alert;
import ecoflow_backend.model.AuditBlock;
import ecoflow_backend.model.AuditChainHead;
import ecoflow_backend.repository.AuditBlockRepository;
import ecoflow_backend.repository.AuditChainHeadRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

@Service
public class AuditService {

    private static final String GENESIS_HASH = "0".repeat(64);

    private final AuditBlockRepository blockRepository;
    private final AuditChainHeadRepository headRepository;

    public AuditService(AuditBlockRepository blockRepository, AuditChainHeadRepository headRepository) {
        this.blockRepository = blockRepository;
        this.headRepository = headRepository;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void append(Alert alert) {
        headRepository.initialize(GENESIS_HASH);
        AuditChainHead head = headRepository.lockHead();
        long index = head.getLastBlockIndex() + 1;
        String previousHash = head.getLastHash();
        String blockHash = calculateHash(index, alert, previousHash);
        blockRepository.append(index, alert.getId(), previousHash, blockHash);
        head.advanceTo(index, blockHash);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public AuditChainDTO readChain() {
        List<AuditBlock> chain = blockRepository.findChain();
        boolean valid = verifyChain(chain);
        List<AuditChainDTO.Block> blocks = chain.stream().map(block -> {
            Alert alert = block.getAlert();
            return new AuditChainDTO.Block(block.getBlockIndex(), alert.getTimestamp(), alert.getId(),
                    alert.getDeviceId(), alert.getMessage(), alert.getMeasuredPower(), alert.getThresholdPower(),
                    block.getPreviousHash(), block.getBlockHash());
        }).toList();
        return new AuditChainDTO(blocks, valid);
    }

    private boolean verifyChain(List<AuditBlock> chain) {
        String previousHash = GENESIS_HASH;
        long expectedIndex = 0;
        for (AuditBlock block : chain) {
            if (block.getBlockIndex() != expectedIndex || !previousHash.equals(block.getPreviousHash())
                    || !calculateHash(expectedIndex, block.getAlert(), previousHash).equals(block.getBlockHash())) {
                return false;
            }
            previousHash = block.getBlockHash();
            expectedIndex++;
        }
        long lastIndex = expectedIndex - 1;
        String lastHash = previousHash;
        return headRepository.findById(1)
                .map(head -> head.getLastBlockIndex() == lastIndex && lastHash.equals(head.getLastHash()))
                .orElse(chain.isEmpty());
    }

    private String calculateHash(long index, Alert alert, String previousHash) {
        // PostgreSQL text cannot contain NUL, so it unambiguously separates the UTF-8 fields.
        String payload = String.join("\0", Long.toString(index), alert.getTimestamp().toString(),
                alert.getId().toString(), alert.getDeviceId(), alert.getMessage(),
                Double.toHexString(alert.getMeasuredPower()), Double.toHexString(alert.getThresholdPower()), previousHash);
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 no está disponible", exception);
        }
    }
}
