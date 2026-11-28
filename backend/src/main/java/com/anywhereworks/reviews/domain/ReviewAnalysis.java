package com.anywhereworks.reviews.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * LLM analysis result for one review. Shares the review's primary key.
 * A PENDING row doubles as a durable work item (outbox): pending rows are re-queued on startup.
 */
@Entity
@Table(name = "review_analysis", indexes = {
        @Index(name = "idx_analysis_account_status", columnList = "account_id, status"),
        @Index(name = "idx_analysis_account_sentiment", columnList = "account_id, sentiment"),
        @Index(name = "idx_analysis_account_polarity", columnList = "account_id, hasPositive, hasNegative")
})
public class ReviewAnalysis {

    @Id
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId
    @JoinColumn(name = "review_id")
    private Review review;

    /** Denormalized tenant id for fast per-account aggregation. */
    @Column(name = "account_id", nullable = false)
    private Long accountId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AnalysisStatus status;

    @Enumerated(EnumType.STRING)
    private AiSentiment sentiment;

    private Double score;
    private Double confidence;

    /**
     * Multi-label polarity derived from the overall label AND topic sentiments, so a review with
     * praise and a complaint counts on both sides (instead of hiding inside one exclusive label).
     */
    private Boolean hasPositive;
    private Boolean hasNegative;

    @Column(length = 500)
    private String summary;

    private String model;
    private Long durationMs;
    private int attempts;

    @Column(length = 1000)
    private String lastError;

    private Instant requestedAt;
    private Instant analyzedAt;

    @OneToMany(mappedBy = "analysis", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ReviewAspect> aspects = new ArrayList<>();

    protected ReviewAnalysis() {}

    public ReviewAnalysis(Review review) {
        this.review = review;
        this.accountId = review.getAccount().getId();
        markPending();
    }

    public void markPending() {
        this.status = AnalysisStatus.PENDING;
        this.attempts = 0;
        this.lastError = null;
        this.requestedAt = Instant.now();
    }

    public void complete(AiSentiment sentiment, double score, double confidence, String summary,
                         String model, long durationMs, List<ReviewAspect> newAspects) {
        this.status = AnalysisStatus.DONE;
        this.sentiment = sentiment;
        this.score = score;
        this.confidence = confidence;
        this.summary = summary;
        this.model = model;
        this.durationMs = durationMs;
        this.attempts++;
        this.lastError = null;
        this.analyzedAt = Instant.now();
        this.aspects.clear();
        for (ReviewAspect a : newAspects) {
            a.attachTo(this);
            this.aspects.add(a);
        }
        derivePolarity();
    }

    /**
     * Recompute hasPositive / hasNegative from the stored overall label and topic sentiments.
     * <ul>
     *   <li>POSITIVE / NEGATIVE overall: that side, plus the other side if any topic is on it.</li>
     *   <li>MIXED overall: both sides.</li>
     *   <li>NEUTRAL overall: both sides only if topics include praise AND a complaint (real pros and cons).
     *       Praise-only or complaint-only topics are minor remarks ("parking can be tricky") and stay neutral.</li>
     * </ul>
     */
    public void derivePolarity() {
        boolean topicPos = false, topicNeg = false;
        for (ReviewAspect a : aspects) {
            if (a.getSentiment() == AiSentiment.POSITIVE || a.getSentiment() == AiSentiment.MIXED) topicPos = true;
            if (a.getSentiment() == AiSentiment.NEGATIVE || a.getSentiment() == AiSentiment.MIXED) topicNeg = true;
        }
        boolean pos, neg;
        switch (sentiment == null ? AiSentiment.NEUTRAL : sentiment) {
            case POSITIVE -> { pos = true; neg = topicNeg; }
            case NEGATIVE -> { pos = topicPos; neg = true; }
            case MIXED -> { pos = true; neg = true; }
            default -> { pos = topicPos && topicNeg; neg = topicPos && topicNeg; }
        }
        this.hasPositive = pos;
        this.hasNegative = neg;
    }

    /** Derived category: POSITIVE, NEGATIVE, MIXED (both sides) or NEUTRAL (neither). */
    public AiSentiment getPolarity() {
        if (status != AnalysisStatus.DONE || hasPositive == null) return null;
        if (hasPositive && hasNegative) return AiSentiment.MIXED;
        if (hasPositive) return AiSentiment.POSITIVE;
        if (hasNegative) return AiSentiment.NEGATIVE;
        return AiSentiment.NEUTRAL;
    }

    /** @return true if the caller should retry */
    public boolean recordFailure(String error, int maxAttempts) {
        this.attempts++;
        this.lastError = error == null ? null : error.substring(0, Math.min(error.length(), 1000));
        if (attempts >= maxAttempts) {
            this.status = AnalysisStatus.FAILED;
            return false;
        }
        return true;
    }

    public Long getId() { return id; }
    public Review getReview() { return review; }
    public Long getAccountId() { return accountId; }
    public AnalysisStatus getStatus() { return status; }
    public AiSentiment getSentiment() { return sentiment; }
    public Double getScore() { return score; }
    public Double getConfidence() { return confidence; }
    public Boolean getHasPositive() { return hasPositive; }
    public Boolean getHasNegative() { return hasNegative; }
    public String getSummary() { return summary; }
    public String getModel() { return model; }
    public Long getDurationMs() { return durationMs; }
    public int getAttempts() { return attempts; }
    public String getLastError() { return lastError; }
    public Instant getAnalyzedAt() { return analyzedAt; }
    public List<ReviewAspect> getAspects() { return aspects; }
}
