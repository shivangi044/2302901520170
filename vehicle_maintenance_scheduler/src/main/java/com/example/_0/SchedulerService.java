package main.java.com.example._0;

import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import java.util.*;

@Service
public class SchedulerService {

    private static final String DEPOT_DATA_HUB = "http://4.224.186.213/evaluation-service/depots";
    private static final String VEHICLE_DATA_HUB = "http://4.224.186.213/evaluation-service/vehicles";
    private static final String ACCESS_TOKEN = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJNYXBDbGFpbXMiOnsiYXVkIjoiaHR0cDovLzIwLjI0NC41Ni4xNDQvZXZhbHVhdGlvbi1zZXJ2aWNlIiwiZW1haWwiOiJzaGl2YW5naXNpbmdoNDM1MEBnbWFpbC5jb20iLCJleHAiOjE3ODA0NjQ3MzAsImlhdCI6MTc4MDQ2MzgzMCwiaXNzIjoiQWZmb3JkIE1lZGljYWwgVGVjaG5vbG9naWVzIFByaXZhdEUgTGltaXRlZCIsImp0aSI6ImIxMzgzMTU3LTdjOTQtNGM2YS04ZGVhLTBjMzg5YmY2OTNiMSIsImxvY2FsZSI6ImVuLUlOIiwibmFtZSI6InNoaXZhbmdpIHNpbmdoIiwic3ViIjoiMTVhZGYxYWYtOTM5MC00MDM3LWE0ZDAtMzMyNWJjN2MyOTIxIn0sImVtYWlsIjoic2hpdmFuZ2lzaW5naDQzNTBAZ21haWwuY29tIiwibmFtZSI6InNoaXZhbmdpIHNpbmdoIiwicm9sbE5vIjoiMjMwMjkwMTUyMDE3MCIsImFjY2Vzc0NvZGUiOiJzZFdXZ2MiLCJjbGllbnRJRCI6IjE1YWRmMWFmLTkzOTAtNDAzNy1hNGQwLTMzMjViYzdjMjkyMSIsImNsaWVudFNlY3JldCI6IlFZWXdIclFhZUhRR3N4Z3oifQ.V4JUSZ4EO0B66hkg-QuMeykZHMGFLi-LoQVPgPmIny8";

    public Map<String, Object> calculateOptimalSchedule(String depotId) {
        LogService.emitSystemLog("backend", "info", "service", "Synchronizing configuration frameworks for depot unit: " + depotId);
        
        int resolvedHoursLimit = fetchDepotBoundaryLimit(depotId);
        if (resolvedHoursLimit <= 0) {
            LogService.emitSystemLog("backend", "warn", "service", "Invalid operational capacity budget returned. Falling back to default limits.");
            resolvedHoursLimit = 50; 
        }

        List<MaintenanceTask> availableTasks = fetchRemoteVehiclePayloads();
        if (availableTasks.isEmpty()) {
            LogService.emitSystemLog("backend", "error", "service", "Unable to pull work elements from vehicle registry.");
            Map<String, Object> failurePayload = new LinkedHashMap<>();
            failurePayload.put("depotId", depotId);
            failurePayload.put("selectedTasks", Collections.emptyList());
            failurePayload.put("optimizedImpactScore", 0);
            return failurePayload;
        }

        int totalTaskCount = availableTasks.size();
        int[][] optimizationGrid = new int[totalTaskCount + 1][resolvedHoursLimit + 1];

        LogService.emitSystemLog("backend", "debug", "service", "Mapping combinatorial calculations matrix across size: " + resolvedHoursLimit);

        for (int rowIdx = 1; rowIdx <= totalTaskCount; rowIdx++) {
            MaintenanceTask currentItem = availableTasks.get(rowIdx - 1);
            int jobWeight = currentItem.getDuration();
            int jobValue = currentItem.getImpact();

            for (int capacityCol = 0; capacityCol <= resolvedHoursLimit; capacityCol++) {
                if (jobWeight <= capacityCol) {
                    int inclusionYield = jobValue + optimizationGrid[rowIdx - 1][capacityCol - jobWeight];
                    int exclusionYield = optimizationGrid[rowIdx - 1][capacityCol];
                    optimizationGrid[rowIdx][capacityCol] = Math.max(inclusionYield, exclusionYield);
                } else {
                    optimizationGrid[rowIdx][capacityCol] = optimizationGrid[rowIdx - 1][capacityCol];
                }
            }
        }

        List<String> assignedTaskIds = new ArrayList<>();
        int remainingCapacity = resolvedHoursLimit;
        
        for (int trackRow = totalTaskCount; trackRow > 0 && remainingCapacity > 0; trackRow--) {
            if (optimizationGrid[trackRow][remainingCapacity] != optimizationGrid[trackRow - 1][remainingCapacity]) {
                MaintenanceTask selectedJob = availableTasks.get(trackRow - 1);
                assignedTaskIds.add(selectedJob.getTaskId());
                remainingCapacity -= selectedJob.getDuration();
            }
        }

        int finalMaxImpact = optimizationGrid[totalTaskCount][resolvedHoursLimit];
        LogService.emitSystemLog("backend", "info", "service", "Knapsack sequence termination success. Total Impact: " + finalMaxImpact);

        Map<String, Object> dispatchPackage = new LinkedHashMap<>();
        dispatchPackage.put("depotId", depotId);
        dispatchPackage.put("allocatedHoursBudget", resolvedHoursLimit);
        dispatchPackage.put("selectedTasks", assignedTaskIds);
        dispatchPackage.put("optimizedImpactScore", finalMaxImpact);

        return dispatchPackage;
    }

    @SuppressWarnings("unchecked")
    private int fetchDepotBoundaryLimit(String targetId) {
        RestTemplate restConnector = new RestTemplate();
        try {
            HttpHeaders clientHeaders = new HttpHeaders();
            clientHeaders.set("Authorization", "Bearer " + ACCESS_TOKEN);
            HttpEntity<String> structuralRequest = new HttpEntity<>(clientHeaders);

            ResponseEntity<List> networkResponse = restConnector.exchange(
                DEPOT_DATA_HUB, HttpMethod.GET, structuralRequest, List.class
            );

            List<Map<String, Object>> depotCollection = networkResponse.getBody();
            if (depotCollection != null) {
                for (Map<String, Object> depotNode : depotCollection) {
                    String extractedId = String.valueOf(depotNode.get("DepotID"));
                    if (extractedId.equalsIgnoreCase(targetId)) {
                        return ((Number) depotNode.get("MechanicHours")).intValue();
                    }
                }
            }
        } catch (Exception runtimeFault) {
            LogService.emitSystemLog("backend", "error", "service", "Depot configuration context synchronization fault: " + runtimeFault.getMessage());
        }
        return 0; 
    }

    @SuppressWarnings("unchecked")
    private List<MaintenanceTask> fetchRemoteVehiclePayloads() {
        RestTemplate restConnector = new RestTemplate();
        List<MaintenanceTask> cleanTaskList = new ArrayList<>();

        try {
            HttpHeaders clientHeaders = new HttpHeaders();
            clientHeaders.set("Authorization", "Bearer " + ACCESS_TOKEN);
            HttpEntity<String> structuralRequest = new HttpEntity<>(clientHeaders);

            ResponseEntity<List> networkResponse = restConnector.exchange(
                VEHICLE_DATA_HUB, HttpMethod.GET, structuralRequest, List.class
            );

            List<Map<String, Object>> serverRawData = networkResponse.getBody();
            if (serverRawData != null) {
                for (Map<String, Object> dataNode : serverRawData) {
                    MaintenanceTask task = new MaintenanceTask();
                    task.setTaskId(String.valueOf(dataNode.get("TaskID")));
                    task.setDuration(((Number) dataNode.get("Duration")).intValue());
                    task.setImpact(((Number) dataNode.get("Impact")).intValue());
                    cleanTaskList.add(task);
                }
            }
        } catch (Exception fetchFault) {
            LogService.emitSystemLog("backend", "error", "service", "Remote tracking server data isolation fault: " + fetchFault.getMessage());
        }

        return cleanTaskList;
    }

    private static class MaintenanceTask {
        private String taskId;
        private int duration;
        private int impact;

        public String getTaskId() { return taskId; }
        public void setTaskId(String taskId) { this.taskId = taskId; }
        public int getDuration() { return duration; }
        public void setDuration(int duration) { this.duration = duration; }
        public int getImpact() { return impact; }
        public void setImpact(int impact) { this.impact = impact; }
    }
}
