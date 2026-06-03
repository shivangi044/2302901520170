package com.example._0;

import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import java.time.Instant;
import java.util.*;

@Service
public class PriorityInboxService {

    private static final String NOTIFICATION_ENDPOINT = "http://4.224.186.213/evaluation-service/notifications";
    private static final String AUTH_BEARER_KEY = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJNYXBDbGFpbXMiOnsiYXVkIjoiaHR0cDovLzIwLjI0NC41Ni4xNDQvZXZhbHVhdGlvbi1zZXJ2aWNlIiwiZW1haWwiOiJzaGl2YW5naXNpbmdoNDM1MEBnbWFpbC5jb20iLCJleHAiOjE3ODA0NjQ3MzAsImlhdCI6MTc4MDQ2MzgzMCwiaXNzIjoiQWZmb3JkIE1lZGljYWwgVGVjaG5vbG9naWVzIFByaXZhdEUgTGltaXRlZCIsImp0aSI6ImIxMzgzMTU3LTdjOTQtNGM2YS04ZGVhLTBjMzg5YmY2OTNiMSIsImxvY2FsZSI6ImVuLUlOIiwibmFtZSI6InNoaXZhbmdpIHNpbmdoIiwic3ViIjoiMTVhZGYxYWYtOTM5MC00MDM3LWE0ZDAtMzMyNWJjN2MyOTIxIn0sImVtYWlsIjoic2hpdmFuZ2lzaW5naDQzNTBAZ21haWwuY29tIiwibmFtZSI6InNoaXZhbmdpIHNpbmdoIiwicm9sbE5vIjoiMjMwMjkwMTUyMDE3MCIsImFjY2Vzc0NvZGUiOiJzZFdXZ2MiLCJjbGllbnRJRCI6IjE1YWRmMWFmLTkzOTAtNDAzNy1hNGQwLTMzMjViYzdjMjkyMSIsImNsaWVudFNlY3JldCI6IlFZWXdIclFhZUhRR3N4Z3oifQ.V4JUSZ4EO0B66hkg-QuMeykZHMGFLi-LoQVPgPmIny8";

    public List<Map<String, Object>> getPrioritizedAlerts(int maxItems) {
        LogService.emitSystemLog("backend", "info", "service", "Contacting remote registry to stream incoming notification events.");

        List<Map<String, Object>> incomingAlertsList = fetchAlertsFromRemoteHub();
        if (incomingAlertsList.isEmpty()) {
            LogService.emitSystemLog("backend", "warn", "service", "Empty server packet received. Sorting loop aborted.");
            return Collections.emptyList();
        }

        List<EvaluatedAlertNode> calculatedNodes = new ArrayList<>();
        
        for (Map<String, Object> nodeMap : incomingAlertsList) {
            String typeKey = String.valueOf(nodeMap.get("Type"));
            String zuluTimestamp = String.valueOf(nodeMap.get("Timestamp"));
            
            long baseCategoryWeight = assignContextualRank(typeKey);
            long epochMilliInstant = Instant.parse(zuluTimestamp).toEpochMilli();
            
            long absoluteComputedScore = (baseCategoryWeight * 2_000_000_000_000L) + epochMilliInstant;

            calculatedNodes.add(new EvaluatedAlertNode(nodeMap, absoluteComputedScore));
        }

        calculatedNodes.sort((nodeA, nodeB) -> Long.compare(nodeB.getCalculatedRank(), nodeA.getCalculatedRank()));

        List<Map<String, Object>> dynamicOutputResult = new ArrayList<>();
        int arraySliceBoundary = Math.min(maxItems, calculatedNodes.size());
        
        for (int i = 0; i < arraySliceBoundary; i++) {
            dynamicOutputResult.add(calculatedNodes.get(i).getOriginPayload());
        }

        LogService.emitSystemLog("backend", "info", "service", "Priority sequencing process completed. Retained items count: " + arraySliceBoundary);
        return dynamicOutputResult;
    }

    private long assignContextualRank(String tag) {
        if (tag == null) return 0L;
        switch (tag.trim()) {
            case "Placement": return 3L;
            case "Result":    return 2L;
            case "Event":     return 1L;
            default:          return 0L;
        }
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> fetchAlertsFromRemoteHub() {
        RestTemplate connectorTemplate = new RestTemplate();
        try {
            HttpHeaders metadataHeaders = new HttpHeaders();
            metadataHeaders.set("Authorization", "Bearer " + AUTH_BEARER_KEY);
            HttpEntity<String> networkFrame = new HttpEntity<>(metadataHeaders);

            ResponseEntity<List> payloadResult = connectorTemplate.exchange(
                NOTIFICATION_ENDPOINT, HttpMethod.GET, networkFrame, List.class
            );

            return (List<Map<String, Object>>) payloadResult.getBody();
        } catch (Exception transactionFault) {
            LogService.emitSystemLog("backend", "error", "service", "HTTP interface validation dropped: " + transactionFault.getMessage());
            return Collections.emptyList();
        }
    }

    private static class EvaluatedAlertNode {
        private final Map<String, Object> originPayload;
        private final long calculatedRank;

        public EvaluatedAlertNode(Map<String, Object> originPayload, long calculatedRank) {
            this.originPayload = originPayload;
            this.calculatedRank = calculatedRank;
        }

        public Map<String, Object> getOriginPayload() { return originPayload; }
        public long getCalculatedRank() { return calculatedRank; }
    }
}