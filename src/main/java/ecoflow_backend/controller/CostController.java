package ecoflow_backend.controller;

import ecoflow_backend.dto.CostSummaryDTO;
import ecoflow_backend.service.CostService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/costs")
public class CostController {
    private final CostService costService;

    public CostController(CostService costService) {
        this.costService = costService;
    }

    @GetMapping("/summary")
    public CostSummaryDTO summary(@RequestParam(required = false) String deviceId,
                                  @RequestParam(required = false) String sector) {
        return costService.summarize(deviceId, sector);
    }
}
