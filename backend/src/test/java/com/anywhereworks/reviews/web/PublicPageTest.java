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

/** Public review link: no login, sentiment only while the business has it on, abuse limits, no private data. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:public;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.insights.debounce-seconds=0",
        "app.insights.poll-ms=200",
        "app.public.max-reviews-per-window=3"
})
class PublicPageTest {

    @Autowired TestRestTemplate http;
    @MockitoBean OllamaClient ollama;

    private ResponseEntity<JsonNode> call(HttpMethod m, String path, HttpHeaders h, Object body) {
        HttpHeaders headers = h == null ? new HttpHeaders() : h;
        headers.setContentType(MediaType.APPLICATION_JSON);
        return http.exchange(path, m, new HttpEntity<>(body, headers), JsonNode.class);
    }

    private static Map<String, Object> review(String content) {
        return Map.of("authorName", "Public Pat", "rating", 2, "title", "Visited today", "content", content);
    }

    @Test
    void publicReviewPage() throws Exception {
        when(ollama.model()).thenReturn("mock-model");
        when(ollama.analyze(anyString(), anyString(), anyString())).thenReturn(new OllamaClient.Result(
                AiSentiment.NEGATIVE, -0.6, 0.9, "slow service",
                List.of(new OllamaClient.AspectResult(Topic.WAIT_TIME, AiSentiment.NEGATIVE))));
        when(ollama.summarize(anyString(), anyString())).thenReturn(new OllamaClient.InsightDraft(
                "Customers mention slow service.", "Many reviews mention waiting.", List.of(),
                List.of(new OllamaClient.InsightItem(Topic.WAIT_TIME, "Slow service"))));

        var login = http.postForEntity("/api/auth/login", Map.of("email", "orders@cozycorner.demo", "password", "demo123"), JsonNode.class).getBody();
        HttpHeaders owner = new HttpHeaders();
        owner.setBearerAuth(login.get("token").asText());
        String slug = call(HttpMethod.GET, "/api/me", owner, null).getBody().get("publicSlug").asText();
        assertThat(slug).startsWith("cozy-corner-bakery-").hasSize("cozy-corner-bakery-".length() + 8);
        String base = "/api/public/" + slug;

        // Opted out: public page shows reviews, no sentiment, no private fields.
        JsonNode page = call(HttpMethod.GET, base, null, null).getBody();
        assertThat(page.get("businessName").asText()).isEqualTo("Cozy Corner Bakery");
        assertThat(page.get("sentimentEnabled").asBoolean()).isFalse();
        assertThat(page.get("summary").get("textSentiment").isNull()).isTrue();
        assertThat(page.get("insight").isNull()).isTrue();
        assertThat(page.toString()).doesNotContain("@cozycorner.demo").doesNotContain("\"id\":");
        JsonNode list = call(HttpMethod.GET, base + "/reviews", null, null).getBody();
        assertThat(list.get("content").get(0).get("analysis").isNull()).isTrue();
        assertThat(call(HttpMethod.GET, base + "/reviews?sentiment=NEGATIVE", null, null).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        // Public submission while opted out: saved, not analysed.
        var created = call(HttpMethod.POST, base + "/reviews", null, review("Lovely bread but the queue was long."));
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(created.getBody().get("source").asText()).isEqualTo("Public link");
        assertThat(created.getBody().get("analysis").isNull()).isTrue();
        verify(ollama, never()).analyze(anyString(), anyString(), anyString());
        // Owner sees it.
        assertThat(call(HttpMethod.GET, "/api/reviews?size=1", owner, null).getBody().get("content").get(0)
                .get("authorName").asText()).isEqualTo("Public Pat");

        // Owner turns sentiment on -> public page shows it.
        long total = call(HttpMethod.POST, "/api/analysis/enable", owner, null).getBody().get("queued").asLong();
        JsonNode on = null;
        for (int i = 0; i < 100; i++) {
            on = call(HttpMethod.GET, base, null, null).getBody();
            if (on.get("insight") != null && "READY".equals(on.get("insight").path("status").asText())) break;
            Thread.sleep(100);
        }
        assertThat(on.get("sentimentEnabled").asBoolean()).isTrue();
        assertThat(on.get("summary").get("textSentiment").get("analysed").asLong()).isEqualTo(total);
        assertThat(on.get("insight").get("headline").asText()).isEqualTo("Customers mention slow service.");
        assertThat(on.get("insight").get("error").isNull()).isTrue();

        // Realtime from the public form: reviewer polls their own review until analysed.
        var mine = call(HttpMethod.POST, base + "/reviews", null, review("Waited twenty minutes for a coffee.")).getBody();
        assertThat(mine.get("analysis").get("status").asText()).isEqualTo("PENDING");
        JsonNode polled = null;
        for (int i = 0; i < 100; i++) {
            polled = call(HttpMethod.GET, base + "/reviews/" + mine.get("id").asLong(), null, null).getBody();
            if ("DONE".equals(polled.get("analysis").get("status").asText())) break;
            Thread.sleep(100);
        }
        assertThat(polled.get("analysis").get("sentiment").asText()).isEqualTo("NEGATIVE");

        // Abuse limits: 3 per window per visitor (2 used), honeypot ignored, unknown link 404,
        // another business's review id not readable through this link.
        assertThat(call(HttpMethod.POST, base + "/reviews", null, review("Third one is still allowed.")).getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(call(HttpMethod.POST, base + "/reviews", null, review("Fourth one is too many.")).getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        var bot = new java.util.HashMap<>(review("Buy cheap stuff at my site now!!"));
        bot.put("website", "http://spam.example");
        long before = call(HttpMethod.GET, base, null, null).getBody().get("summary").get("totalReviews").asLong();
        assertThat(call(HttpMethod.POST, base + "/reviews", null, bot).getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(call(HttpMethod.GET, base, null, null).getBody().get("summary").get("totalReviews").asLong()).isEqualTo(before);
        assertThat(call(HttpMethod.GET, "/api/public/no-such-business", null, null).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.GET, base + "/reviews/1", null, null).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.POST, base + "/reviews", null, Map.of("authorName", "", "rating", 9, "title", "", "content", "x"))
                .getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        // Owner turns sentiment off -> public sentiment disappears.
        call(HttpMethod.POST, "/api/analysis/disable", owner, null);
        JsonNode off = call(HttpMethod.GET, base, null, null).getBody();
        assertThat(off.get("sentimentEnabled").asBoolean()).isFalse();
        assertThat(off.get("insight").isNull()).isTrue();
    }
}
