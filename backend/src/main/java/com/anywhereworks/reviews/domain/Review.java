package com.anywhereworks.reviews.domain;

import jakarta.persistence.*;

import java.time.LocalDate;

@Entity
@Table(name = "reviews", indexes = {
        @Index(name = "idx_review_account_rating", columnList = "account_id, rating"),
        @Index(name = "idx_review_account_date", columnList = "account_id, reviewDate")
})
public class Review {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id")
    private Account account;

    @Column(nullable = false)
    private String authorName;

    @Column(nullable = false)
    private int rating;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, length = 2000)
    private String content;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Sentiment sentiment;

    @Column(nullable = false)
    private String source;

    @Column(nullable = false)
    private LocalDate reviewDate;

    @OneToOne(mappedBy = "review", fetch = FetchType.LAZY)
    private ReviewAnalysis analysis;

    protected Review() {}

    public Review(Account account, String authorName, int rating, String title, String content,
                  Sentiment sentiment, String source, LocalDate reviewDate) {
        this.account = account;
        this.authorName = authorName;
        this.rating = rating;
        this.title = title;
        this.content = content;
        this.sentiment = sentiment;
        this.source = source;
        this.reviewDate = reviewDate;
    }

    public Long getId() { return id; }
    public Account getAccount() { return account; }
    public String getAuthorName() { return authorName; }
    public int getRating() { return rating; }
    public String getTitle() { return title; }
    public String getContent() { return content; }
    public Sentiment getSentiment() { return sentiment; }
    public String getSource() { return source; }
    public LocalDate getReviewDate() { return reviewDate; }
    public ReviewAnalysis getAnalysis() { return analysis; }
}
