package ecoflow_backend.controller;

import ecoflow_backend.dto.AuditChainDTO;
import ecoflow_backend.service.AuditService;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/audit")
public class AuditController {

    private final AuditService auditService;

    public AuditController(AuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping("/chain")
    public ResponseEntity<AuditChainDTO> getChain() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(auditService.readChain());
    }
}
