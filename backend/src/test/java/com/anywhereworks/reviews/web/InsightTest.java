package com.anywhereworks.reviews.web;

import com.anywhereworks.reviews.analysis.OllamaClient;
import com.anywhereworks.reviews.domain.AiSentiment;
import com.anywhereworks.reviews.domain.Topic;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/** Account review summary: generated after analysis, grounded in data, refreshed on new reviews, opt-in only. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:insight;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.insights.debounce-seconds=0",
        "app.insights.poll-ms=200"
})
class InsightTest {

    @Autowired TestRestTemplate http;
    @MockitoBean OllamaClient ollama;

    private HttpHeaders login(String email) {
        var res = http.postForEntity("/api/auth/login", Map.of("email", email, "password", "demo123"), JsonNode.class);
        var h = new HttpHeaders();
        h.setBearerAuth(res.getBody().get("token").asText());
        h.setContentType(MediaType.APPLICATION_JSON);
        return h;
    }

    private ResponseEntity<JsonNode> call(HttpMethod m, String path, HttpHeaders h, Object body) {
        return http.exchange(path, m, new HttpEntity<>(body, h), JsonNode.class);
    }

    private JsonNode waitFor(HttpHeaders h, Predicate<JsonNode> cond) throws InterruptedException {
        JsonNode last = null;
        for (int i = 0; i < 150; i++) {
            last = call(HttpMethod.GET, "/api/reviews/insights", h, null).getBody();
            if (cond.test(last)) return last;
            Thread.sleep(100);
        }
        throw new AssertionError("condition not met: " + last);
    }

    @Test
    void summaryLifecycle() throws Exception {
        when(ollama.model()).thenReturn("mock-model");
        // Every review: staff praised, wait time criticised. Nothing about price.
        when(ollama.analyze(anyString(), anyString(), anyString())).thenReturn(new OllamaClient.Result(
                AiSentiment.MIXED, 0.1, 0.9, "friendly staff but long wait",
                List.of(new OllamaClient.AspectResult(Topic.STAFF, AiSentiment.POSITIVE),
                        new OllamaClient.AspectResult(Topic.WAIT_TIME, AiSentiment.NEGATIVE))));
        // Model output includes an unsupported claim (PRICE praise) that must be dropped.
        when(ollama.summarize(anyString(), anyString())).thenReturn(new OllamaClient.InsightDraft(
                "Friendly staff, long waits.", "Customers like the staff but mention waiting.",
                List.of(new OllamaClient.InsightItem(Topic.STAFF, "Friendly staff"),
                        new OllamaClient.InsightItem(Topic.PRICE, "Great prices")),
                List.of(new OllamaClient.InsightItem(Topic.WAIT_TIME, "Long waits"))));

        HttpHeaders h = login("care@pawsomepets.demo");

        // Opted out: no summary.
        assertThat(call(HttpMethod.GET, "/api/reviews/insights", h, null).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        long total = call(HttpMethod.POST, "/api/analysis/enable", h, null).getBody().get("queued").asLong();

        JsonNode ready = waitFor(h, n -> "READY".equals(n.get("status").asText()) && !n.get("updating").asBoolean());
        assertThat(ready.get("headline").asText()).isEqualTo("Friendly staff, long waits.");
        assertThat(ready.get("basedOnAnalysed").asLong()).isEqualTo(total);
        // Generated once, after the whole batch (not once per review).
        verify(ollama, times(1)).summarize(anyString(), anyString());
        // Grounding: PRICE dropped, mention counts are real.
        assertThat(ready.get("pros")).hasSize(1);
        assertThat(ready.get("pros").get(0).get("topic").asText()).isEqualTo("STAFF");
        assertThat(ready.get("pros").get(0).get("mentions").asLong()).isEqualTo(total);
        assertThat(ready.get("cons").get(0).get("mentions").asLong()).isEqualTo(total);
        // Clicking an item (topic + side) lists exactly the counted reviews.
        assertThat(call(HttpMethod.GET, "/api/reviews?topic=WAIT_TIME&sentiment=NEGATIVE", h, null).getBody()
                .get("totalElements").asLong()).isEqualTo(total);
        assertThat(call(HttpMethod.GET, "/api/reviews?topic=WAIT_TIME&sentiment=POSITIVE", h, null).getBody()
                .get("totalElements").asLong()).isZero();

        // The prompt is built from aggregated data and per-review notes, not raw review text.
        var data = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(ollama).summarize(anyString(), data.capture());
        assertThat(data.getValue()).contains("STAFF (Staff): " + total + " / 0 / 0")
                .contains("friendly staff but long wait");

        // Realtime: a new review triggers one regeneration.
        call(HttpMethod.POST, "/api/reviews", h, Map.of("authorName", "T", "rating", 4, "title", "t", "content", "new"));
        JsonNode refreshed = waitFor(h, n -> n.get("basedOnAnalysed").asLong() == total + 1 && !n.get("stale").asBoolean());
        assertThat(refreshed.get("pros").get(0).get("mentions").asLong()).isEqualTo(total + 1);
        verify(ollama, times(2)).summarize(anyString(), anyString());

        // Manual refresh.
        assertThat(call(HttpMethod.POST, "/api/reviews/insights/refresh", h, null).getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        for (int i = 0; i < 50 && mockingDetails(ollama).getInvocations().stream()
                .filter(inv -> inv.getMethod().getName().equals("summarize")).count() < 3; i++) Thread.sleep(100);
        verify(ollama, times(3)).summarize(anyString(), anyString());

        // Opt out: hidden again.
        call(HttpMethod.POST, "/api/analysis/disable", h, null);
        assertThat(call(HttpMethod.GET, "/api/reviews/insights", h, null).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }
}
