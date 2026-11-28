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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * Full opt-in lifecycle against a fresh in-memory DB (seeded by DataSeeder) with a mocked LLM:
 * disabled -> enable (analyse all) -> realtime -> disable (hidden, not analysed) -> re-enable (catch up).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:optin;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.analysis.concurrency=2"
})
class SentimentOptInTest {

    @Autowired TestRestTemplate http;
    @MockitoBean OllamaClient ollama;

    private HttpHeaders login(String email) {
        var res = http.postForEntity("/api/auth/login", Map.of("email", email, "password", "demo123"), JsonNode.class);
        var h = new HttpHeaders();
        h.setBearerAuth(res.getBody().get("token").asText());
        h.setContentType(MediaType.APPLICATION_JSON);
        return h;
    }

    private ResponseEntity<JsonNode> get(String path, HttpHeaders h) {
        return http.exchange(path, HttpMethod.GET, new HttpEntity<>(h), JsonNode.class);
    }

    private ResponseEntity<JsonNode> post(String path, Object body, HttpHeaders h) {
        return http.exchange(path, HttpMethod.POST, new HttpEntity<>(body, h), JsonNode.class);
    }

    private JsonNode waitForAnalysis(HttpHeaders h, long expectedDone) throws InterruptedException {
        JsonNode summary = null;
        for (int i = 0; i < 100; i++) {
            summary = get("/api/reviews/summary", h).getBody();
            if (summary.get("analysis").get("done").asLong() == expectedDone
                    && summary.get("analysis").get("pending").asLong() == 0) return summary;
            Thread.sleep(100);
        }
        throw new AssertionError("analysis did not finish: " + summary);
    }

    private static Map<String, Object> review(String content) {
        return Map.of("authorName", "Test", "rating", 3, "title", "t", "content", content);
    }

    @Test
    void optInLifecycle() throws Exception {
        when(ollama.model()).thenReturn("mock-model");
        when(ollama.analyze(anyString(), anyString(), anyString())).thenReturn(new OllamaClient.Result(
                AiSentiment.NEUTRAL, 0.0, 0.9, "mock summary",
                List.of(new OllamaClient.AspectResult(Topic.STAFF, AiSentiment.POSITIVE),
                        new OllamaClient.AspectResult(Topic.WAIT_TIME, AiSentiment.NEGATIVE))));

        HttpHeaders bob = login("bob@bobsdental.demo");

        // 1. New account: opted out. Only reviews, no sentiment anywhere.
        assertThat(get("/api/me", bob).getBody().get("sentimentEnabled").asBoolean()).isFalse();
        JsonNode summary = get("/api/reviews/summary", bob).getBody();
        long total = summary.get("totalReviews").asLong();
        assertThat(total).isBetween(50L, 100L);
        assertThat(summary.get("sentimentEnabled").asBoolean()).isFalse();
        assertThat(summary.get("textSentiment").isNull()).isTrue();
        assertThat(summary.get("analysis").isNull()).isTrue();
        assertThat(get("/api/reviews/topics", bob).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(get("/api/reviews/trend", bob).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(get("/api/reviews?sentiment=POSITIVE", bob).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(get("/api/reviews?size=1", bob).getBody().get("content").get(0).get("analysis").isNull()).isTrue();

        // Review added while opted out: saved, never sent to the LLM.
        var created = post("/api/reviews", review("added while disabled"), bob);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(created.getBody().get("analysis").isNull()).isTrue();
        total++;
        Thread.sleep(300);
        verify(ollama, never()).analyze(anyString(), anyString(), anyString());

        // 2. Enable: first time analyses every review.
        var enabled = post("/api/analysis/enable", null, bob).getBody();
        assertThat(enabled.get("queued").asLong()).isEqualTo(total);
        summary = waitForAnalysis(bob, total);
        assertThat(summary.get("textSentiment").get("both").asLong()).isEqualTo(total); // mock = praise + complaint
        assertThat(get("/api/reviews/topics", bob).getStatusCode()).isEqualTo(HttpStatus.OK);
        verify(ollama, times((int) total)).analyze(anyString(), anyString(), anyString());

        // 3. Realtime: a new review is analysed via pub/sub.
        var live = post("/api/reviews", review("realtime"), bob).getBody();
        assertThat(live.get("analysis").get("status").asText()).isEqualTo("PENDING");
        total++;
        waitForAnalysis(bob, total);

        // 4. Disable: sentiment hidden, new reviews not analysed, results kept.
        assertThat(post("/api/analysis/disable", null, bob).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        summary = get("/api/reviews/summary", bob).getBody();
        assertThat(summary.get("textSentiment").isNull()).isTrue();
        assertThat(get("/api/reviews/topics", bob).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(get("/api/reviews?size=1", bob).getBody().get("content").get(0).get("analysis").isNull()).isTrue();
        clearInvocations(ollama);
        post("/api/reviews", review("added after disabling"), bob);
        total++;
        Thread.sleep(300);
        verify(ollama, never()).analyze(anyString(), anyString(), anyString());

        // 5. Re-enable: stored results come back, only the gap is analysed.
        var again = post("/api/analysis/enable", null, bob).getBody();
        assertThat(again.get("queued").asLong()).isEqualTo(1);
        waitForAnalysis(bob, total);
        verify(ollama, times(1)).analyze(anyString(), anyString(), anyString());

        // Other tenants are unaffected and still opted out.
        HttpHeaders gym = login("team@urbanfit.demo");
        assertThat(get("/api/me", gym).getBody().get("sentimentEnabled").asBoolean()).isFalse();
    }
}
