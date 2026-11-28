package com.anywhereworks.reviews.web;

import com.anywhereworks.reviews.analysis.InsightService;
import com.anywhereworks.reviews.auth.AuthInterceptor;
import com.anywhereworks.reviews.domain.AccountInsight;
import com.anywhereworks.reviews.domain.AnalysisStatus;
import com.anywhereworks.reviews.domain.Topic;
import com.anywhereworks.reviews.repo.AccountInsightRepository;
import com.anywhereworks.reviews.repo.ReviewAnalysisRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Google-style overall review summary for the logged-in account (opted-in accounts only). */
@RestController
@RequestMapping("/api/reviews/insights")
public class InsightController {

    public record InsightItemDto(String topic, String label, String text, long mentions) {}

    /**
     * status: WAITING (analysis still running), GENERATING, READY, FAILED, NONE (not enough data).
     * updating = a newer version is being written while this one is shown.
     * stale = new reviews were analysed since this version (a refresh is scheduled).
     * Mention counts come from the database, not from the model; items with no supporting data are dropped.
     */
    public record InsightDto(String status, boolean updating, boolean stale, String headline, String summary,
                             List<InsightItemDto> pros, List<InsightItemDto> cons, Integer basedOnAnalysed,
                             long analysedNow, long pendingNow, String model, Instant generatedAt, Long durationMs,
                             String error) {}

    private final InsightService insightService;
    private final AccountInsightRepository insights;
    private final ReviewAnalysisRepository analyses;
    private final ReviewQueryService queries;

    public InsightController(InsightService insightService, AccountInsightRepository insights,
                             ReviewAnalysisRepository analyses, ReviewQueryService queries) {
        this.insightService = insightService;
        this.insights = insights;
        this.analyses = analyses;
        this.queries = queries;
    }

    @GetMapping
    public InsightDto get(@RequestAttribute(AuthInterceptor.ACCOUNT_ID_ATTR) Long accountId) {
        queries.requireSentimentEnabled(accountId);
        return view(accountId);
    }

    /** Current summary for an account (caller has already checked access / opt-in). Also used by the public page. */
    public InsightDto view(Long accountId) {
        long done = 0, pending = 0;
        for (Object[] row : analyses.countByStatus(accountId)) {
            if (row[0] == AnalysisStatus.DONE) done = (Long) row[1];
            if (row[0] == AnalysisStatus.PENDING) pending = (Long) row[1];
        }
        AccountInsight row = insights.findById(accountId).orElse(null);
        if (row == null || !row.hasContent()) {
            String status = pending > 0 ? "WAITING"
                    : row == null ? "NONE"
                    : row.getStatus() == AccountInsight.Status.FAILED ? "FAILED"
                    : "GENERATING";
            return new InsightDto(status, false, false, null, null, List.of(), List.of(), null, done, pending,
                    null, null, null, row == null ? null : row.getLastError());
        }
        Map<Topic, long[]> counts = insightService.topicCounts(accountId);
        return new InsightDto(row.getStatus().name(),
                row.isUpdating() || insightService.isGenerating(accountId),
                row.getStaleSince() != null,
                row.getHeadline(), row.getSummary(),
                ground(insightService.readItems(row.getProsJson()), counts, 0),
                ground(insightService.readItems(row.getConsJson()), counts, 1),
                row.getBasedOnAnalysed(), done, pending, row.getModel(), row.getGeneratedAt(), row.getDurationMs(),
                row.getLastError());
    }

    @PostMapping("/refresh")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void refresh(@RequestAttribute(AuthInterceptor.ACCOUNT_ID_ATTR) Long accountId) {
        queries.requireSentimentEnabled(accountId);
        insightService.requestRefresh(accountId);
    }

    /** side 0 = praise, 1 = complaint. Drop items the data does not support; attach real mention counts. */
    private static List<InsightItemDto> ground(List<InsightService.Item> items, Map<Topic, long[]> counts, int side) {
        return items.stream()
                .map(i -> {
                    Topic t = Topic.valueOf(i.topic());
                    long n = counts.getOrDefault(t, new long[3])[side];
                    return new InsightItemDto(t.name(), t.label(), i.text(), n);
                })
                .filter(i -> i.mentions() > 0)
                .sorted(Comparator.comparingLong(InsightItemDto::mentions).reversed())
                .toList();
    }
}
