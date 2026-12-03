package com.dbu.noncafe.integration.registrar;

import com.dbu.noncafe.common.RegistrarUnavailableException;
import com.dbu.noncafe.config.AppProperties;
import java.net.http.HttpClient;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Registrar client. Talks to the demo Mock Registrar today and to ICT's real API later: only the base URL and
 * key change. THE CONTRACT IS OUR PROPOSAL, NOT A CONFIRMED ICT API (see docs/REGISTRAR_API_CONTRACT.md):
 *   POST {base}/api/v1/students/lookup   header X-Api-Key   body {"studentId":"..."}
 *   200 -> student record      404 -> {"error":"student_not_found"}
 * Anything else (timeouts, 5xx, 401/403, wrong body) is "Registrar unavailable", never "not found".
 */
@Component
public class HttpRegistrarClient implements RegistrarClient {
    private static final Logger log = LoggerFactory.getLogger(HttpRegistrarClient.class);
    private static final int MAX_ATTEMPTS = 2; // one retry, only for network errors / 5xx

    private static final class RetryableException extends RuntimeException {
        RetryableException(String message) { super(message); }
    }

    private final RestClient client;

    public HttpRegistrarClient(AppProperties props) {
        AppProperties.Registrar cfg = props.registrar();
        if (blank(cfg.baseUrl()) || blank(cfg.apiKey())) {
            throw new IllegalStateException("REGISTRAR_BASE_URL and REGISTRAR_API_KEY are required");
        }
        boolean https = cfg.baseUrl().startsWith("https://");
        boolean local = cfg.baseUrl().startsWith("http://localhost") || cfg.baseUrl().startsWith("http://127.0.0.1");
        if (!https && !local && !cfg.allowInsecureHttp()) {
            throw new IllegalStateException(
                    "REGISTRAR_BASE_URL must use https:// (set REGISTRAR_ALLOW_INSECURE_HTTP=true ONLY for a private demo network)");
        }
        HttpClient http = HttpClient.newBuilder().connectTimeout(cfg.connectTimeout()).build(); // pooled connections
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(cfg.readTimeout());
        this.client = RestClient.builder()
                .baseUrl(cfg.baseUrl())
                .requestFactory(factory)
                .defaultHeader("X-Api-Key", cfg.apiKey())
                .build();
    }

    @Override
    public Optional<RegistrarStudent> findByStudentId(String studentId) {
        RuntimeException last = null;
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                return call(studentId);
            } catch (RetryableException | RestClientException e) {
                last = e;
                log.warn("Registrar call failed (attempt {}/{}): {}", attempt, MAX_ATTEMPTS, e.getClass().getSimpleName());
            }
        }
        throw new RegistrarUnavailableException("Registrar did not answer", last);
    }

    private Optional<RegistrarStudent> call(String studentId) {
        return client.post()
                .uri("/api/v1/students/lookup")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("studentId", studentId))
                .exchange((request, response) -> {
                    int status = response.getStatusCode().value();
                    if (status == 200) {
                        RegistrarStudent dto = response.bodyTo(RegistrarStudent.class);
                        // Defence in depth: the answer must be about the student we asked for.
                        if (dto == null || dto.studentId() == null || !dto.studentId().equalsIgnoreCase(studentId)) {
                            throw new RegistrarUnavailableException("Registrar returned an unexpected record");
                        }
                        return Optional.of(dto);
                    }
                    if (status == 404) {
                        // A bare 404 could be a wrong URL, so require the explicit "student_not_found" body.
                        if (isStudentNotFound(response)) {
                            return Optional.<RegistrarStudent>empty();
                        }
                        throw new RegistrarUnavailableException("Registrar returned 404 without a student_not_found body");
                    }
                    if (status >= 500 || status == 429) {
                        throw new RetryableException("Registrar HTTP " + status);
                    }
                    // 400/401/403 etc: configuration problem (bad key, blocked IP). Do not retry; alert ICT.
                    throw new RegistrarUnavailableException("Registrar rejected the request (HTTP " + status + ")");
                });
    }

    private static boolean isStudentNotFound(RestClient.RequestHeadersSpec.ConvertibleClientHttpResponse response) {
        try {
            Map<String, Object> body = response.bodyTo(new ParameterizedTypeReference<Map<String, Object>>() {});
            return body != null && "student_not_found".equals(body.get("error"));
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static boolean blank(String s) { return s == null || s.isBlank(); }
}
