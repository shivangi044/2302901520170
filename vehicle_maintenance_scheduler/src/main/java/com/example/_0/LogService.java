package main.java.com.example._0;

import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestTemplate;
import java.util.Collections;

public class LogService {

    private static final String TARGET_ENDPOINT = "http://4.224.186.213/evaluation-service/logs";
    
    private static final String AUTH_TOKEN = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJNYXBDbGFpbXMiOnsiYXVkIjoiaHR0cDovLzIwLjI0NC41Ni4xNDQvZXZhbHVhdGlvbi1zZXJ2aWNlIiwiZW1haWwiOiJzaGl2YW5naXNpbmdoNDM1MEBnbWFpbC5jb20iLCJleHAiOjE3ODA0NjQ3MzAsImlhdCI6MTc4MDQ2MzgzMCwiaXNzIjoiQWZmb3JkIE1lZGljYWwgVGVjaG5vbG9naWVzIFByaXZhdEUgTGltaXRlZCIsImp0aSI6ImIxMzgzMTU3LTdjOTQtNGM2YS04ZGVhLTBjMzg5YmY2OTNiMSIsImxvY2FsZSI6ImVuLUlOIiwibmFtZSI6InNoaXZhbmdpIHNpbmdoIiwic3ViIjoiMTVhZGYxYWYtOTM5MC00MDM3LWE0ZDAtMzMyNWJjN2MyOTIxIn0sImVtYWlsIjoic2hpdmFuZ2lzaW5naDQzNTBAZ21haWwuY29tIiwibmFtZSI6InNoaXZhbmdpIHNpbmdoIiwicm9sbE5vIjoiMjMwMjkwMTUyMDE3MCIsImFjY2Vzc0NvZGUiOiJzZFdXZ2MiLCJjbGllbnRJRCI6IjE1YWRmMWFmLTkzOTAtNDAzNy1hNGQwLTMzMjViYzdjMjkyMSIsImNsaWVudFNlY3JldCI6IlFZWXdIclFhZUhRR3N4Z3oifQ.V4JUSZ4EO0B66hkg-QuMeykZHMGFLi-LoQVPgPmIny8";

    /**
     * @param applicationStack 
     * @param severityLevel     
     * @param subsystemPkg      
     * @param traceDetails     
     */
    public static void emitSystemLog(String applicationStack, String severityLevel, String subsystemPkg, String traceDetails) {
        RestTemplate networkClient = new RestTemplate();

        try {
            HttpHeaders customHeaders = new HttpHeaders();
            customHeaders.setContentType(MediaType.APPLICATION_JSON);
            customHeaders.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));
            customHeaders.set("Authorization", "Bearer " + AUTH_TOKEN);

            String rawJsonBody = String.format(
                "{\"stack\":\"%s\",\"level\":\"%s\",\"package\":\"%s\",\"message\":\"%s\"}",
                applicationStack, severityLevel, subsystemPkg, traceDetails
            );

            HttpEntity<String> outgoingRequest = new HttpEntity<>(rawJsonBody, customHeaders);

            String networkResponse = networkClient.postForObject(TARGET_ENDPOINT, outgoingRequest, String.class);
            
            System.out.println("[Log Telemetry Success] Service responded with: " + networkResponse);

        } catch (Exception pipelineException) {
            System.err.println("[Telemetry Pipeline Failure] Unable to route runtime metrics: " 
                + pipelineException.getMessage());
        }
    }
}