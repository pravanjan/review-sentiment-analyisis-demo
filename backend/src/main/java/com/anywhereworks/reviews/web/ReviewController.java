package com.anywhereworks.reviews.web;

import com.anywhereworks.reviews.analysis.ReviewService;
import com.anywhereworks.reviews.auth.AuthInterceptor;
import com.anywhereworks.reviews.domain.AiSentiment;
import com.anywhereworks.reviews.domain.Topic;
import com.anywhereworks.reviews.web.Dtos.*;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/** All endpoints are scoped to the account resolved from the bearer token. */
@RestController
@RequestMapping("/api/reviews")
public class ReviewController {

    private final ReviewQueryService queries;
    private final ReviewService reviewService;

    public ReviewController(ReviewQueryService queries, ReviewService reviewService) {
        this.queries = queries;
        this.reviewService = reviewService;
    }

    @GetMapping("/summary")
    public ReviewSummary summary(@RequestAttribute(AuthInterceptor.ACCOUNT_ID_ATTR) Long accountId) {
        return queries.summary(accountId);
    }

    @GetMapping("/topics")
    public List<TopicStat> topics(@RequestAttribute(AuthInterceptor.ACCOUNT_ID_ATTR) Long accountId) {
        return queries.topics(accountId);
    }

    @GetMapping("/trend")
    public List<TrendPoint> trend(@RequestAttribute(AuthInterceptor.ACCOUNT_ID_ATTR) Long accountId,
                                  @RequestParam(defaultValue = "12") int weeks) {
        return queries.trend(accountId, Math.clamp(weeks, 1, 52));
    }

    @GetMapping
    public PageResponse<ReviewDto> list(@RequestAttribute(AuthInterceptor.ACCOUNT_ID_ATTR) Long accountId,
                                        @RequestParam(required = false) Integer rating,
                                        @RequestParam(required = false) AiSentiment sentiment,
                                        @RequestParam(required = false) Topic topic,
                                        @RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "10") int size,
                                        @RequestParam(defaultValue = "newest") String sort) {
        if (rating != null && (rating < 1 || rating > 5)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "rating must be 1-5");
        }
        var pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, 50), toSort(sort));
        return queries.search(accountId, rating, sentiment, topic, pageable);
    }

    /** Ingest a review: saved immediately, analysed asynchronously, dashboard notified via SSE. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReviewDto create(@RequestAttribute(AuthInterceptor.ACCOUNT_ID_ATTR) Long accountId,
                            @Valid @RequestBody CreateReviewRequest req) {
        var review = reviewService.create(accountId, req.authorName(), req.rating(), req.title(), req.content(),
                req.source());
        if (!queries.sentimentEnabled(accountId)) {
            return ReviewDto.withoutAnalysis(review);
        }
        return new ReviewDto(review.getId(), review.getAuthorName(), review.getRating(), review.getTitle(),
                review.getContent(), review.getSentiment().name(), review.getSource(), review.getReviewDate(),
                AnalysisDto.pending(), false);
    }

    private static Sort toSort(String sort) {
        return switch (sort) {
            case "oldest" -> Sort.by("reviewDate").ascending().and(Sort.by("id"));
            case "highest" -> Sort.by("rating").descending().and(Sort.by("reviewDate").descending());
            case "lowest" -> Sort.by("rating").ascending().and(Sort.by("reviewDate").descending());
            default -> Sort.by("reviewDate").descending().and(Sort.by("id").descending());
        };
    }
}
