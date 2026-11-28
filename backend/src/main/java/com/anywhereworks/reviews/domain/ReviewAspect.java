package com.anywhereworks.reviews.domain;

import jakarta.persistence.*;

/** One topic mentioned in a review, with its own sentiment (e.g. STAFF=POSITIVE, BILLING=NEGATIVE). */
@Entity
@Table(name = "review_aspect", indexes = {
        @Index(name = "idx_aspect_account_topic", columnList = "account_id, topic")
})
public class ReviewAspect {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "analysis_id")
    private ReviewAnalysis analysis;

    @Column(name = "account_id", nullable = false)
    private Long accountId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Topic topic;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AiSentiment sentiment;

    protected ReviewAspect() {}

    public ReviewAspect(Topic topic, AiSentiment sentiment) {
        this.topic = topic;
        this.sentiment = sentiment;
    }

    void attachTo(ReviewAnalysis analysis) {
        this.analysis = analysis;
        this.accountId = analysis.getAccountId();
    }

    public Long getId() { return id; }
    public Topic getTopic() { return topic; }
    public AiSentiment getSentiment() { return sentiment; }
}
