package dev.alecescasa.schoolgate.sis;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatusCode;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.util.List;

/**
 * Talks to the outside school information system over REST.
 *
 * <ul>
 *   <li><b>Timeouts</b> come from spring.http.clients.* (connect 2s, read 5s), applied by Spring Boot
 *       to the injected RestClient.Builder.</li>
 *   <li><b>Retries</b>: {@code @Retryable} (Spring Framework 7) wraps this bean in a proxy, like
 *       {@code @Transactional} does. A failure that may be temporary (5xx, timeout, connection refused)
 *       is tried up to 2 more times, waiting 200 ms, then 400 ms. A 4xx is not retried.</li>
 * </ul>
 */
@Component
public class SisClient {

    private final RestClient restClient;

    public SisClient(RestClient.Builder builder, SisProperties properties) {
        this.restClient = builder.baseUrl(properties.baseUrl()).build();
    }

    @Retryable(includes = SisUnavailableException.class, maxRetries = 2, delay = 200, multiplier = 2)
    public List<SisStudent> fetchStudents(String schoolId) {
        try {
            List<SisStudent> students = restClient.get()
                    .uri("/schools/{schoolId}/students", schoolId)
                    .retrieve()
                    .onStatus(HttpStatusCode::is5xxServerError, (request, response) -> {
                        throw new SisUnavailableException("SIS answered " + response.getStatusCode(), null);
                    })
                    .onStatus(HttpStatusCode::is4xxClientError, (request, response) -> {
                        throw new SisRejectedException("SIS answered " + response.getStatusCode());
                    })
                    .body(new ParameterizedTypeReference<List<SisStudent>>() {
                    });
            return students == null ? List.of() : students;
        } catch (ResourceAccessException e) {
            // Timeouts and connection errors arrive here.
            throw new SisUnavailableException("SIS could not be reached", e);
        }
    }
}
