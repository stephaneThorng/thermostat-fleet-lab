package com.lab.installation.adapter.in.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.lab.IntegrationTest;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** US1 through real HTTP calls, against MariaDB (Testcontainers): statuses, Problem Details and outbox row. */
@IntegrationTest
class InstallationControllerTest {

    private static final String CUSTOMER_ID = "22222222-2222-2222-2222-222222222222";

    @LocalServerPort
    private int port;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private JsonMapper jsonMapper;

    private RestClient http;

    @BeforeEach
    void createClient() {
        http = RestClient.builder()
                .baseUrl("http://localhost:" + port)
                .defaultStatusHandler(status -> true, (request, response) -> {})
                .build();
    }

    @Test
    void shouldScheduleInstallation() {
        var response = post("/installations", validRequest());

        assertThat(response.status()).isEqualTo(HttpStatus.CREATED);
        UUID id = UUID.fromString(response.body().get("id").asString());
        assertThat(statusOf(id)).isEqualTo("SCHEDULED");
    }

    @Test
    void shouldRejectInvalidSerialNumberAsProblemDetails() {
        Map<String, Object> request = new HashMap<>(validRequest());
        request.put("serialNumber", "VT-12");

        var response = post("/installations", request);

        assertThat(response.status()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.contentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON.toString());
        assertThat(response.body().get("type").asString()).isEqualTo("/problems/invalid-request");
    }

    @Test
    void shouldRejectMissingField() {
        Map<String, Object> request = new HashMap<>(validRequest());
        request.remove("customerId");

        var response = post("/installations", request);

        assertThat(response.status()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.body().get("detail").asString()).isEqualTo("customerId is required");
    }

    @Test
    void shouldCompleteInstallationAndRecordInstallationCompletedInOutbox() {
        UUID id = scheduledInstallation();

        var response = post("/installations/" + id + "/complete", null);

        assertThat(response.status()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(statusOf(id)).isEqualTo("COMPLETED");
        List<Map<String, Object>> messages = outboxMessagesOf(id);
        assertThat(messages).hasSize(1);
        assertThat(messages.getFirst()).containsEntry("event_type", "InstallationCompleted");
        JsonNode payload = jsonMapper.readTree((String) messages.getFirst().get("payload"));
        assertThat(payload.get("installationId").asString()).isEqualTo(id.toString());
        assertThat(payload.get("customerId").asString()).isEqualTo(CUSTOMER_ID);
        assertThat(payload.get("serialNumber").asString()).isEqualTo("VT-00001234");
        assertThat(payload.get("completedAt").isString()).isTrue();
    }

    @Test
    void shouldRecordTheTraceOfTheRequestWithItsEventSoThatConsumersLogUnderTheSameTraceId() {
        UUID id = scheduledInstallation();
        String traceId = "4bf92f3577b34da6a3ce929d0e0e4736";

        http.post()
                .uri("/installations/" + id + "/complete")
                .header("traceparent", "00-" + traceId + "-00f067aa0ba902b7-01")
                .retrieve()
                .toBodilessEntity();

        String traceParent = jdbc.queryForObject(
                "SELECT trace_parent FROM outbox_message WHERE aggregate_id = ?", String.class, id.toString());
        assertThat(traceParent).startsWith("00-" + traceId + "-");
    }

    @Test
    void shouldCancelInstallationAndRecordInstallationCancelledInOutbox() {
        UUID id = scheduledInstallation();

        var response = post("/installations/" + id + "/cancel", null);

        assertThat(response.status()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(statusOf(id)).isEqualTo("CANCELLED");
        assertThat(outboxMessagesOf(id))
                .singleElement()
                .satisfies(message -> assertThat(message).containsEntry("event_type", "InstallationCancelled"));
    }

    @Test
    void shouldRefuseToCompleteCancelledInstallationWithConflict() {
        UUID id = scheduledInstallation();
        post("/installations/" + id + "/cancel", null);

        var response = post("/installations/" + id + "/complete", null);

        assertThat(response.status()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.body().get("type").asString()).isEqualTo("/problems/invalid-status-transition");
        assertThat(statusOf(id)).isEqualTo("CANCELLED");
        assertThat(outboxMessagesOf(id))
                .extracting(message -> message.get("event_type"))
                .containsExactly("InstallationCancelled");
    }

    @Test
    void shouldRefuseToCancelCompletedInstallationWithConflict() {
        UUID id = scheduledInstallation();
        post("/installations/" + id + "/complete", null);

        var response = post("/installations/" + id + "/cancel", null);

        assertThat(response.status()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(statusOf(id)).isEqualTo("COMPLETED");
    }

    @Test
    void shouldAnswerNotFoundForUnknownInstallation() {
        var response = post("/installations/" + UUID.randomUUID() + "/complete", null);

        assertThat(response.status()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.body().get("type").asString()).isEqualTo("/problems/installation-not-found");
    }

    @Test
    void shouldGiveTheTraceIdInEveryProblemSoThatSupportFindsTheLogs() {
        String traceId = "4bf92f3577b34da6a3ce929d0e0e4736";
        String traceParent = "00-" + traceId + "-00f067aa0ba902b7-01";

        JsonNode ours = postWithTrace("/installations/" + UUID.randomUUID() + "/complete", traceParent);
        JsonNode framework = postWithTrace("/installations/not-a-uuid/complete", traceParent);

        assertThat(ours.get("traceId").asString()).isEqualTo(traceId);
        assertThat(framework.get("traceId").asString()).isEqualTo(traceId);
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void shouldLogTheSessionOfTheCallerSoThatAllItsActionsAreFoundTogether(CapturedOutput output) {
        // HAProxy sends both: the baggage is read only with a traceparent.
        String sessionId = "5f2b8c1e9a7d4e3fb6c0a1d2e3f4a5b6";

        http.post()
                .uri("/installations")
                .contentType(MediaType.APPLICATION_JSON)
                .header("traceparent", "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01")
                .header("baggage", "session.id=" + sessionId)
                .body(validRequest())
                .retrieve()
                .toBodilessEntity();

        assertThat(output.getOut().lines().filter(line -> line.contains("\"message\":\"installation scheduled\"")))
                .isNotEmpty()
                .allSatisfy(line -> assertThat(line).contains("\"session\":{\"id\":\"" + sessionId + "\"}"));
    }

    @Test
    void shouldAnswerBadRequestForMalformedIdentifier() {
        var response = post("/installations/not-a-uuid/complete", null);

        assertThat(response.status()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.body().get("type").asString()).isEqualTo("/problems/invalid-request");
    }

    private UUID scheduledInstallation() {
        return UUID.fromString(
                post("/installations", validRequest()).body().get("id").asString());
    }

    private static Map<String, Object> validRequest() {
        return Map.of(
                "customerId", CUSTOMER_ID,
                "street", "12 rue des Lilas",
                "postalCode", "75011",
                "city", "Paris",
                "serialNumber", "VT-00001234",
                "scheduledAt", "2026-12-22T09:00:00Z");
    }

    private Response post(String path, Map<String, Object> body) {
        var request = http.post().uri(path).contentType(MediaType.APPLICATION_JSON);
        if (body != null) {
            request.body(body);
        }
        return request.exchange((req, res) -> {
            String text = new String(res.getBody().readAllBytes());
            String contentType = res.getHeaders().getContentType() == null
                    ? ""
                    : res.getHeaders().getContentType().toString();
            return new Response(
                    HttpStatus.valueOf(res.getStatusCode().value()),
                    contentType,
                    text.isEmpty() ? jsonMapper.nullNode() : jsonMapper.readTree(text));
        });
    }

    private JsonNode postWithTrace(String path, String traceParent) {
        return jsonMapper.readTree(http.post()
                .uri(path)
                .header("traceparent", traceParent)
                .retrieve()
                .body(String.class));
    }

    private String statusOf(UUID id) {
        return jdbc.queryForObject("SELECT status FROM installation WHERE id = ?", String.class, id.toString());
    }

    private List<Map<String, Object>> outboxMessagesOf(UUID id) {
        return jdbc.queryForList(
                "SELECT event_type, payload FROM outbox_message WHERE aggregate_id = ? ORDER BY occurred_at",
                id.toString());
    }

    private record Response(HttpStatus status, String contentType, JsonNode body) {}
}
