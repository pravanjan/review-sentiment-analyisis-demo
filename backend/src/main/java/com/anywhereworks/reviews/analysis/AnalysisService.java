package com.anywhereworks.reviews.analysis;

import com.anywhereworks.reviews.domain.AnalysisStatus;
import com.anywhereworks.reviews.domain.ReviewAnalysis;
import com.anywhereworks.reviews.repo.AccountRepository;
import com.anywhereworks.reviews.repo.ReviewAnalysisRepository;
import com.anywhereworks.reviews.repo.ReviewRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.*;

/** One-time / backfill analysis for one account or all accounts. */
@Service
public class AnalysisService {

    public enum Mode {
        /** Only reviews without a successful analysis (new, pending, failed). Safe to re-run. */
        MISSING,
        /** Re-analyse everything, e.g. after changing the model or prompt. */
        ALL
    }

    public record RunResult(Long accountId, Mode mode, int queued) {}

    public record StatusCounts(long total, long done, long pending, long failed, long notStarted) {}

    private final ReviewRepository reviews;
    private final ReviewAnalysisRepository analyses;
    private final AnalysisWorker worker;
    private final AccountRepository accounts;

    public AnalysisService(ReviewRepository reviews, ReviewAnalysisRepository analyses, AnalysisWorker worker,
                           AccountRepository accounts) {
        this.accounts = accounts;
        this.reviews = reviews;
        this.analyses = analyses;
        this.worker = worker;
    }

    /**
     * Opt in: turn the flag on and analyse every review not analysed yet (first time = all of them).
     * From then on new reviews are analysed in realtime via ReviewCreated.
     */
    @Transactional
    public RunResult enable(Long accountId) {
        accounts.findById(accountId).orElseThrow().setSentimentEnabled(true);
        accounts.flush(); // run() queries rely on the flag
        return run(accountId, Mode.MISSING);
    }

    /** Opt out: hide sentiment and stop analysing. Stored results are kept for a later re-enable. */
    @Transactional
    public void disable(Long accountId) {
        accounts.findById(accountId).orElseThrow().setSentimentEnabled(false);
    }

    /** @param accountId null = every opted-in account. Disabled accounts are never analysed. */
    @Transactional
    public RunResult run(Long accountId, Mode mode) {
        List<Long> ids = mode == Mode.ALL ? reviews.findAllIds(accountId) : reviews.findIdsNotAnalyzed(accountId);
        Map<Long, ReviewAnalysis> existing = new HashMap<>();
        analyses.findAllById(ids).forEach(a -> existing.put(a.getId(), a));

        List<ReviewAnalysis> toSave = new ArrayList<>();
        for (Long id : ids) {
            ReviewAnalysis a = existing.get(id);
            if (a == null) {
                toSave.add(new ReviewAnalysis(reviews.getReferenceById(id)));
            } else {
                a.markPending();
            }
        }
        analyses.saveAll(toSave);

        // Enqueue after commit so workers see the PENDING rows.
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                ids.forEach(id -> worker.enqueue(id, AnalysisWorker.PRIORITY_BATCH));
            }
        });
        return new RunResult(accountId, mode, ids.size());
    }

    @Transactional(readOnly = true)
    public StatusCounts status(Long accountId) {
        Map<AnalysisStatus, Long> counts = new EnumMap<>(AnalysisStatus.class);
        for (Object[] row : analyses.countByStatus(accountId)) {
            counts.put((AnalysisStatus) row[0], (Long) row[1]);
        }
        return toCounts(reviews.countByAccount(accountId), counts);
    }

    /** Per-account status for the admin view. */
    @Transactional(readOnly = true)
    public Map<Long, StatusCounts> statusAllAccounts(Map<Long, Long> reviewTotals) {
        Map<Long, Map<AnalysisStatus, Long>> byAccount = new HashMap<>();
        for (Object[] row : analyses.countByAccountAndStatus()) {
            byAccount.computeIfAbsent((Long) row[0], k -> new EnumMap<>(AnalysisStatus.class))
                    .put((AnalysisStatus) row[1], (Long) row[2]);
        }
        Map<Long, StatusCounts> out = new LinkedHashMap<>();
        reviewTotals.forEach((acc, total) ->
                out.put(acc, toCounts(total, byAccount.getOrDefault(acc, Map.of()))));
        return out;
    }

    private static StatusCounts toCounts(long total, Map<AnalysisStatus, Long> c) {
        long done = c.getOrDefault(AnalysisStatus.DONE, 0L);
        long pending = c.getOrDefault(AnalysisStatus.PENDING, 0L);
        long failed = c.getOrDefault(AnalysisStatus.FAILED, 0L);
        return new StatusCounts(total, done, pending, failed, Math.max(0, total - done - pending - failed));
    }
}
