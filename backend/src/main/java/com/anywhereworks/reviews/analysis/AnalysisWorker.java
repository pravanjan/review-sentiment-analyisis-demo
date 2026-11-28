package com.anywhereworks.reviews.analysis;

import com.anywhereworks.reviews.domain.AnalysisStatus;
import com.anywhereworks.reviews.domain.ReviewAnalysis;
import com.anywhereworks.reviews.domain.ReviewAspect;
import com.anywhereworks.reviews.repo.ReviewAnalysisRepository;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Subscriber side of the pipeline: consumes review ids from a priority queue and runs the LLM.
 * Realtime (newly created) reviews jump ahead of bulk/backfill work.
 */
@Component
public class AnalysisWorker {

    private static final Logger log = LoggerFactory.getLogger(AnalysisWorker.class);
    public static final int PRIORITY_REALTIME = 0;
    public static final int PRIORITY_BATCH = 10;

    private record Task(long reviewId, int priority, long seq) {}

    private final PriorityBlockingQueue<Task> queue = new PriorityBlockingQueue<>(64,
            Comparator.comparingInt(Task::priority).thenComparingLong(Task::seq));
    private final Set<Long> queued = ConcurrentHashMap.newKeySet();
    private final Set<Long> realtimeIds = ConcurrentHashMap.newKeySet();
    private final AtomicLong seq = new AtomicLong();
    private final AtomicLong inFlight = new AtomicLong();

    private final ReviewAnalysisRepository analyses;
    private final OllamaClient ollama;
    private final ApplicationEventPublisher events;
    private final TransactionTemplate tx;
    private final ExecutorService workers;
    private final ScheduledExecutorService retryScheduler = Executors.newSingleThreadScheduledExecutor();
    private final int maxAttempts;
    private volatile boolean running = true;

    public AnalysisWorker(ReviewAnalysisRepository analyses, OllamaClient ollama, ApplicationEventPublisher events,
                          PlatformTransactionManager txManager,
                          @Value("${app.analysis.concurrency:2}") int concurrency,
                          @Value("${app.analysis.max-attempts:3}") int maxAttempts) {
        this.analyses = analyses;
        this.ollama = ollama;
        this.events = events;
        this.tx = new TransactionTemplate(txManager);
        this.maxAttempts = maxAttempts;
        this.workers = Executors.newFixedThreadPool(concurrency, r -> {
            Thread t = new Thread(r, "analysis-worker");
            t.setDaemon(true);
            return t;
        });
        for (int i = 0; i < concurrency; i++) workers.submit(this::loop);
    }

    // ---- publishers -> queue ----

    /** Realtime path: enqueue only after the review's transaction commits, so the worker can see it. */
    @TransactionalEventListener
    public void onReviewCreated(Events.ReviewCreated e) {
        if (!e.analyze()) return; // account has sentiment analysis disabled
        realtimeIds.add(e.reviewId());
        enqueue(e.reviewId(), PRIORITY_REALTIME);
    }

    /** Recovery: anything left PENDING (crash, restart) for opted-in accounts is picked up again. */
    @EventListener(ApplicationReadyEvent.class)
    @org.springframework.core.annotation.Order(10)
    public void recoverPending() {
        List<Long> pending = analyses.findPendingIdsForEnabledAccounts();
        pending.forEach(id -> enqueue(id, PRIORITY_BATCH));
        if (!pending.isEmpty()) log.info("Re-queued {} pending analyses", pending.size());
    }

    public void enqueue(long reviewId, int priority) {
        if (queued.add(reviewId)) {
            queue.put(new Task(reviewId, priority, seq.incrementAndGet()));
        }
    }

    public int queueSize() { return queue.size(); }
    public long inFlight() { return inFlight.get(); }

    // ---- consumer ----

    private void loop() {
        while (running) {
            Task task;
            try {
                task = queue.take();
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                return;
            }
            queued.remove(task.reviewId());
            inFlight.incrementAndGet();
            try {
                process(task.reviewId());
            } catch (Exception ex) {
                log.error("Unexpected error analysing review {}", task.reviewId(), ex);
            } finally {
                inFlight.decrementAndGet();
            }
        }
    }

    private record Snapshot(Long accountId, String industry, String title, String content) {}

    private void process(long reviewId) {
        Snapshot snap = tx.execute(s -> analyses.findForProcessing(reviewId)
                .filter(a -> a.getStatus() == AnalysisStatus.PENDING)
                // Opted out after being queued: leave PENDING; re-enabling re-queues it.
                .filter(a -> a.getReview().getAccount().isSentimentEnabled())
                .map(a -> new Snapshot(a.getAccountId(), a.getReview().getAccount().getIndustry(),
                        a.getReview().getTitle(), a.getReview().getContent()))
                .orElse(null));
        if (snap == null) return; // already done / removed

        boolean realtime = realtimeIds.remove(reviewId);
        long start = System.nanoTime();
        try {
            OllamaClient.Result r = ollama.analyze(snap.industry(), snap.title(), snap.content());
            long ms = (System.nanoTime() - start) / 1_000_000;
            String polarity = tx.execute(s -> {
                ReviewAnalysis a = analyses.findById(reviewId).orElseThrow();
                List<ReviewAspect> aspects = r.aspects().stream()
                        .map(x -> new ReviewAspect(x.topic(), x.sentiment())).toList();
                a.complete(r.sentiment(), r.score(), r.confidence(), r.summary(), ollama.model(), ms, aspects);
                return a.getPolarity().name();
            });
            log.debug("Analysed review {} in {} ms: model={} polarity={}", reviewId, ms, r.sentiment(), polarity);
            publishSafely(new Events.AnalysisCompleted(snap.accountId(), reviewId, "DONE",
                    polarity, r.summary(),
                    r.aspects().stream().map(x -> x.topic().name()).toList(), ms, realtime));
        } catch (Exception ex) {
            log.warn("Analysis failed for review {}: {}", reviewId, ex.toString());
            Boolean retry = tx.execute(s -> analyses.findById(reviewId)
                    .map(a -> a.recordFailure(ex.toString(), maxAttempts)).orElse(false));
            if (Boolean.TRUE.equals(retry)) {
                if (realtime) realtimeIds.add(reviewId);
                retryScheduler.schedule(() -> enqueue(reviewId, realtime ? PRIORITY_REALTIME : PRIORITY_BATCH),
                        5, TimeUnit.SECONDS);
            } else {
                publishSafely(new Events.AnalysisCompleted(snap.accountId(), reviewId, "FAILED",
                        null, null, List.of(), null, realtime));
            }
        }
    }

    /** The analysis is already committed; a failing subscriber must not turn it into a retry. */
    private void publishSafely(Object event) {
        try {
            events.publishEvent(event);
        } catch (Exception ex) {
            log.warn("Event subscriber failed for {}: {}", event, ex.toString());
        }
    }

    @PreDestroy
    void shutdown() {
        running = false;
        workers.shutdownNow();
        retryScheduler.shutdownNow();
    }
}
