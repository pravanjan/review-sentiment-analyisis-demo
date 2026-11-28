package com.anywhereworks.reviews.analysis;

import java.util.List;

/**
 * In-process pub/sub events (Spring ApplicationEventPublisher).
 * To move to a broker (Kafka / RabbitMQ / Redis Streams), publish these to a topic instead and
 * have AnalysisWorker consume from it; the DB PENDING status already acts as the durable outbox.
 */
public final class Events {
    private Events() {}

    /**
     * A new review was saved for an account. Published inside the create transaction.
     * analyze = account has sentiment analysis enabled, so a PENDING analysis was created.
     */
    public record ReviewCreated(Long accountId, Long reviewId, boolean analyze) {}

    /** The account's review summary changed state (GENERATING / READY / FAILED, or updating). */
    public record InsightsUpdated(Long accountId, String status, boolean updating) {}

    /** Analysis of one review finished (successfully or permanently failed). sentiment = derived polarity. */
    public record AnalysisCompleted(Long accountId, Long reviewId, String status, String sentiment,
                                    String summary, List<String> topics, Long durationMs, boolean realtime) {}
}
