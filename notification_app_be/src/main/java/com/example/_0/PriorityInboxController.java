package com.example._0;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/notifications")
public class PriorityInboxController {

    @Autowired
    private PriorityInboxService sortingInfrastructure;

    @GetMapping("/priority")
    public ResponseEntity<Map<String, Object>> queryPriorityFeeds(@RequestParam(value = "n", defaultValue = "10") int countLimit) {
        LogService.emitSystemLog("backend", "info", "controller", "Incoming GET API route called to fetch priority dashboard.");
        
        List<Map<String, Object>> sortedRecords = sortingInfrastructure.getPrioritizedAlerts(countLimit);
        
        Map<String, Object> structuralEnvelope = new LinkedHashMap<>();
        structuralEnvelope.put("timestamp", java.time.Instant.now().toString());
        structuralEnvelope.put("recordsRequested", countLimit);
        structuralEnvelope.put("recordsReturned", sortedRecords.size());
        structuralEnvelope.put("notifications", sortedRecords);

        return ResponseEntity.ok(structuralEnvelope);
    }
}