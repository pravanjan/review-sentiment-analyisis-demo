package com.anywhereworks.reviews.domain;

import jakarta.persistence.*;

import java.time.Instant;

/**
 * LLM-written review summary for one account ("review highlights"), built from stored per-review analyses.
 * staleSince marks that new analyses arrived after generation; a scheduler regenerates (debounced).
 */
@Entity
@Table(name = "account_insight")
public class AccountInsight {

    public enum Status { GENERATING, READY, FAILED }

    @Id
    private Long accountId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;

    /** true while a new version is being generated and an older READY version is still shown. */
    private boolean updating;

    @Column(length = 300)
    private String headline;

    @Column(length = 1500)
    private String summary;

    /** JSON arrays of {topic, text}; mention counts are computed from live data at read time. */
    @Column(length = 4000)
    private String prosJson;

    @Column(length = 4000)
    private String consJson;

    private String model;
    private Long durationMs;
    private Integer basedOnAnalysed;
    private Instant generatedAt;
    private Instant staleSince;

    @Column(length = 1000)
    private String lastError;

    protected AccountInsight() {}

    public AccountInsight(Long accountId) {
        this.accountId = accountId;
        this.status = Status.GENERATING;
    }

    public boolean hasContent() { return headline != null; }

    public void markStale(Instant at) {
        if (staleSince == null || at.isBefore(staleSince)) staleSince = at;
    }

    public void startGenerating() {
        if (hasContent()) {
            updating = true;
        } else {
            status = Status.GENERATING;
        }
    }

    public void complete(String headline, String summary, String prosJson, String consJson, String model,
                         long durationMs, int basedOnAnalysed, Instant staleAtStart) {
        this.status = Status.READY;
        this.updating = false;
        this.headline = headline;
        this.summary = summary;
        this.prosJson = prosJson;
        this.consJson = consJson;
        this.model = model;
        this.durationMs = durationMs;
        this.basedOnAnalysed = basedOnAnalysed;
        this.generatedAt = Instant.now();
        this.lastError = null;
        // Clear the marker only if nothing new arrived while generating.
        if (staleSince != null && staleAtStart != null && !staleSince.isAfter(staleAtStart)) staleSince = null;
    }

    public void fail(String error) {
        this.updating = false;
        if (!hasContent()) this.status = Status.FAILED;
        this.lastError = error == null ? null : error.substring(0, Math.min(error.length(), 1000));
        this.staleSince = null; // avoid a retry loop; user can refresh
    }

    public Long getAccountId() { return accountId; }
    public Status getStatus() { return status; }
    public boolean isUpdating() { return updating; }
    public String getHeadline() { return headline; }
    public String getSummary() { return summary; }
    public String getProsJson() { return prosJson; }
    public String getConsJson() { return consJson; }
    public String getModel() { return model; }
    public Long getDurationMs() { return durationMs; }
    public Integer getBasedOnAnalysed() { return basedOnAnalysed; }
    public Instant getGeneratedAt() { return generatedAt; }
    public Instant getStaleSince() { return staleSince; }
    public String getLastError() { return lastError; }
}
