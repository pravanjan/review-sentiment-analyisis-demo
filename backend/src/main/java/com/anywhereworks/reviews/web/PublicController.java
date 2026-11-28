package com.anywhereworks.reviews.web;

import com.anywhereworks.reviews.analysis.ReviewService;
import com.anywhereworks.reviews.domain.Account;
import com.anywhereworks.reviews.domain.AiSentiment;
import com.anywhereworks.reviews.domain.Topic;
import com.anywhereworks.reviews.repo.AccountRepository;
import com.anywhereworks.reviews.repo.ReviewRepository;
import com.anywhereworks.reviews.web.Dtos.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Public, unauthenticated review page for one business (/r/{slug}).
 * Anyone with the link can read reviews and write one. Sentiment (AI summary, breakdown, per-review labels)
 * is included only while the business has sentiment analysis turned on. No emails or internal ids/progress.
 */
@RestController
@RequestMapping("/api/public/{slug}")
public class PublicController {

    public record PublicBusiness(String businessName, String industry, boolean sentimentEnabled,
                                 PublicSummary summary, InsightController.InsightDto insight) {}

    public record PublicSummary(long totalReviews, double averageRating, Map<Integer, Long> ratingCounts,
                                Map<String, Long> ratingSentimentCounts, SentimentBreakdown textSentiment,
                                Double averageSentimentScore, String model) {}

    /** website = honeypot: hidden in the form; bots that fill it are silently ignored. */
    public record PublicReviewRequest(@NotBlank @Size(max = 100) String authorName,
                                      @Min(1) @Max(5) int rating,
                                      @NotBlank @Size(max = 200) String title,
                                      @NotBlank @Size(min = 10, max = 2000) String content,
                                      String website) {}

    private final AccountRepository accounts;
    private final ReviewRepository reviews;
    private final ReviewService reviewService;
    private final ReviewQueryService queries;
    private final InsightController insights;
    private final int maxPerWindow;
    private final long windowSeconds;
    private final Map<String, Deque<Instant>> submissions = new ConcurrentHashMap<>();

    public PublicController(AccountRepository accounts, ReviewRepository reviews, ReviewService reviewService,
                            ReviewQueryService queries, InsightController insights,
                            @Value("${app.public.max-reviews-per-window:5}") int maxPerWindow,
                            @Value("${app.public.window-seconds:600}") long windowSeconds) {
        this.accounts = accounts;
        this.reviews = reviews;
        this.reviewService = reviewService;
        this.queries = queries;
        this.insights = insights;
        this.maxPerWindow = maxPerWindow;
        this.windowSeconds = windowSeconds;
    }

    private Account account(String slug) {
        return accounts.findByPublicSlug(slug)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Review page not found"));
    }

    @GetMapping
    @Transactional(readOnly = true)
    public PublicBusiness business(@PathVariable String slug) {
        Account a = account(slug);
        ReviewSummary s = queries.summary(a.getId());
        boolean on = a.isSentimentEnabled();
        var summary = new PublicSummary(s.totalReviews(), s.averageRating(), s.ratingCounts(), s.ratingSentimentCounts(),
                on ? s.textSentiment() : null, on ? s.averageSentimentScore() : null,
                on && s.analysis() != null ? s.analysis().model() : null);
        var insight = on ? publicInsight(insights.view(a.getId())) : null;
        return new PublicBusiness(a.getBusinessName(), a.getIndustry(), on, summary, insight);
    }

    /** Strip internal diagnostics from the summary before it goes public. */
    private static InsightController.InsightDto publicInsight(InsightController.InsightDto i) {
        return new InsightController.InsightDto(i.status(), i.updating(), i.stale(), i.headline(), i.summary(),
                i.pros(), i.cons(), i.basedOnAnalysed(), i.analysedNow(), i.pendingNow(), i.model(),
                i.generatedAt(), null, null);
    }

    @GetMapping("/reviews")
    public PageResponse<ReviewDto> list(@PathVariable String slug,
                                        @RequestParam(required = false) Integer rating,
                                        @RequestParam(required = false) AiSentiment sentiment,
                                        @RequestParam(required = false) Topic topic,
                                        @RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "10") int size) {
        Account a = account(slug);
        if (rating != null && (rating < 1 || rating > 5)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "rating must be 1-5");
        }
        var pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, 20),
                Sort.by("reviewDate").descending().and(Sort.by("id").descending()));
        // Same rules as the dashboard: sentiment only while opted in (filters 409 otherwise).
        return queries.search(a.getId(), rating, sentiment, topic, pageable);
    }

    /** The reviewer polls their own review to see its analysis result. */
    @GetMapping("/reviews/{id}")
    @Transactional(readOnly = true)
    public ReviewDto one(@PathVariable String slug, @PathVariable Long id) {
        Account a = account(slug);
        var r = reviews.findById(id)
                .filter(x -> x.getAccount().getId().equals(a.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return a.isSentimentEnabled() ? ReviewDto.from(r) : ReviewDto.withoutAnalysis(r);
    }

    @PostMapping("/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    public ReviewDto submit(@PathVariable String slug, @Valid @RequestBody PublicReviewRequest req,
                            HttpServletRequest http) {
        Account a = account(slug);
        if (req.website() != null && !req.website().isBlank()) {
            // Honeypot filled: pretend success, store nothing.
            return new ReviewDto(-1L, req.authorName(), req.rating(), req.title(), req.content(), null, "Public link",
                    java.time.LocalDate.now(), null, false);
        }
        throttle(slug + "|" + http.getRemoteAddr());
        var review = reviewService.create(a.getId(), req.authorName(), req.rating(), req.title(), req.content(),
                "Public link");
        return a.isSentimentEnabled()
                ? new ReviewDto(review.getId(), review.getAuthorName(), review.getRating(), review.getTitle(),
                        review.getContent(), review.getSentiment().name(), review.getSource(), review.getReviewDate(),
                        AnalysisDto.pending(), false)
                : ReviewDto.withoutAnalysis(review);
    }

    /** Sliding-window limit per visitor and page (in memory; use a shared store when running several instances). */
    private void throttle(String key) {
        Instant now = Instant.now(), cutoff = now.minusSeconds(windowSeconds);
        Deque<Instant> q = submissions.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (q) {
            while (!q.isEmpty() && q.peekFirst().isBefore(cutoff)) q.pollFirst();
            if (q.size() >= maxPerWindow) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                        "Too many reviews from you just now. Please try again later.");
            }
            q.addLast(now);
        }
    }
}
