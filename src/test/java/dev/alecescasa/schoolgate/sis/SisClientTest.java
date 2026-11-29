package dev.alecescasa.schoolgate.sis;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.resilience.annotation.EnableResilientMethods;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * The SIS client against a fake HTTP server (MockRestServiceServer). A small Spring context is
 * started on purpose: @Retryable only works through Spring's proxy, so we test the bean Spring
 * builds, not a plain "new SisClient(...)".
 */
@SpringJUnitConfig
class SisClientTest {

    private static final String URL = "http://sis.test/schools/school-1/students";
    private static final String ONE_STUDENT = """
            [{"studentNumber": "S-1", "firstName": "Ana", "lastName": "Reyes",
              "gradeLevel": "Grade 4", "section": "Rosal", "active": true}]
            """;

    @Configuration
    @EnableResilientMethods
    static class Config {

        @Bean
        RestClient.Builder restClientBuilder() {
            return RestClient.builder();
        }

        @Bean
        MockRestServiceServer server(RestClient.Builder builder) {
            return MockRestServiceServer.bindTo(builder).build();
        }

        @Bean
        SisClient sisClient(RestClient.Builder builder, MockRestServiceServer server) {
            // "server" is a parameter so it binds to the builder before the client is built.
            return new SisClient(builder, new SisProperties("http://sis.test"));
        }
    }

    @Autowired
    SisClient client;
    @Autowired
    MockRestServiceServer server;

    @BeforeEach
    void reset() {
        server.reset();
    }

    @Test
    void aTemporaryServerErrorIsRetriedAndThenSucceeds() {
        server.expect(once(), requestTo(URL)).andRespond(withServerError());
        server.expect(once(), requestTo(URL)).andRespond(withSuccess(ONE_STUDENT, MediaType.APPLICATION_JSON));

        List<SisStudent> students = client.fetchStudents("school-1");

        assertThat(students).extracting(SisStudent::studentNumber).containsExactly("S-1");
        server.verify(); // both calls happened
    }

    @Test
    void itGivesUpAfterThreeAttempts() {
        server.expect(times(3), requestTo(URL)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThatThrownBy(() -> client.fetchStudents("school-1"))
                .isInstanceOf(SisUnavailableException.class);
        server.verify();
    }

    @Test
    void aClientErrorIsNotRetried() {
        server.expect(once(), requestTo(URL)).andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThatThrownBy(() -> client.fetchStudents("school-1"))
                .isInstanceOf(SisRejectedException.class);
        server.verify(); // exactly one call: retrying a 404 would be pointless
    }
}
