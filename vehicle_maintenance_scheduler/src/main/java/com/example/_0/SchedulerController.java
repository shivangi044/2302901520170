package main.java.com.example._0;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/schedule")
public class SchedulerController {

    @Autowired
    private SchedulerService optimizationEngine;

    @GetMapping("/{depotId}")
    public ResponseEntity<Map<String, Object>> getDepotSchedule(@PathVariable String depotId) {
        LogService.emitSystemLog("backend", "info", "controller", "API tracking layer reading parameters for location identifier.");
        Map<String, Object> processingOutput = optimizationEngine.calculateOptimalSchedule(depotId);
        return ResponseEntity.ok(processingOutput);
    }
}