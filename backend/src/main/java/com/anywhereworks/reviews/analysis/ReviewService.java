package com.anywhereworks.reviews.analysis;

import com.anywhereworks.reviews.domain.Review;
import com.anywhereworks.reviews.domain.ReviewAnalysis;
import com.anywhereworks.reviews.domain.Sentiment;
import com.anywhereworks.reviews.repo.AccountRepository;
import com.anywhereworks.reviews.repo.ReviewAnalysisRepository;
import com.anywhereworks.reviews.repo.ReviewRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/** Publisher side: saving a review creates a PENDING analysis and publishes ReviewCreated. */
@Service
public class ReviewService {

    private final AccountRepository accounts;
    private final ReviewRepository reviews;
    private final ReviewAnalysisRepository analyses;
    private final ApplicationEventPublisher events;

    public ReviewService(AccountRepository accounts, ReviewRepository reviews,
                         ReviewAnalysisRepository analyses, ApplicationEventPublisher events) {
        this.accounts = accounts;
        this.reviews = reviews;
        this.analyses = analyses;
        this.events = events;
    }

    @Transactional
    public Review create(Long accountId, String authorName, int rating, String title, String content, String source) {
        var account = accounts.getReferenceById(accountId);
        Review review = reviews.save(new Review(account, authorName.trim(), rating, title.trim(), content.trim(),
                Sentiment.fromRating(rating), source == null || source.isBlank() ? "Website" : source.trim(),
                LocalDate.now()));
        boolean analyze = accounts.findById(accountId).map(a -> a.isSentimentEnabled()).orElse(false);
        if (analyze) {
            analyses.save(new ReviewAnalysis(review));
        }
        events.publishEvent(new Events.ReviewCreated(accountId, review.getId(), analyze));
        return review;
    }
}
