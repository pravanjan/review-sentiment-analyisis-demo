package com.anywhereworks.reviews.domain;

import jakarta.persistence.*;

import java.time.Instant;

/** A SaaS customer (a business) that collects reviews. */
@Entity
@Table(name = "accounts")
public class Account {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String businessName;

    @Column(nullable = false)
    private String industry;

    @Column(nullable = false, unique = true)
    private String loginEmail;

    @Column(nullable = false)
    private String passwordHash;

    /** Unguessable code for the public review page (/r/{publicSlug}). */
    @Column(unique = true)
    private String publicSlug;

    /** Customer opted in to sentiment analysis. Null only for rows created before the column existed. */
    private Boolean sentimentEnabled;
    private Instant sentimentEnabledAt;

    protected Account() {}

    public Account(String businessName, String industry, String loginEmail, String passwordHash) {
        this.businessName = businessName;
        this.industry = industry;
        this.loginEmail = loginEmail;
        this.passwordHash = passwordHash;
        this.sentimentEnabled = false;
    }

    public void setSentimentEnabled(boolean enabled) {
        if (enabled && !isSentimentEnabled()) this.sentimentEnabledAt = Instant.now();
        this.sentimentEnabled = enabled;
    }

    public Long getId() { return id; }
    public String getBusinessName() { return businessName; }
    public String getIndustry() { return industry; }
    public String getLoginEmail() { return loginEmail; }
    public String getPasswordHash() { return passwordHash; }
    public String getPublicSlug() { return publicSlug; }
    public void setPublicSlug(String publicSlug) { this.publicSlug = publicSlug; }
    public boolean isSentimentEnabled() { return Boolean.TRUE.equals(sentimentEnabled); }
    public Boolean getSentimentEnabledRaw() { return sentimentEnabled; }
    public Instant getSentimentEnabledAt() { return sentimentEnabledAt; }
}
