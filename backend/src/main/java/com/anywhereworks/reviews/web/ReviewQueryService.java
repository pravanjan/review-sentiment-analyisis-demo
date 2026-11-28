package com.anywhereworks.reviews.web;

import com.anywhereworks.reviews.analysis.AnalysisService;
import com.anywhereworks.reviews.analysis.AnalysisWorker;
import com.anywhereworks.reviews.analysis.OllamaClient;
import com.anywhereworks.reviews.domain.AiSentiment;
import com.anywhereworks.reviews.domain.Sentiment;
import com.anywhereworks.reviews.domain.Topic;
import com.anywhereworks.reviews.repo.AccountRepository;
import com.anywhereworks.reviews.repo.ReviewAspectRepository;
import com.anywhereworks.reviews.repo.ReviewAnalysisRepository;
import com.anywhereworks.reviews.repo.ReviewRepository;
import com.anywhereworks.reviews.web.Dtos.*;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

@Service
@Transactional(readOnly = true)
public class ReviewQueryService {

    private final ReviewRepository reviews;
    private final ReviewAnalysisRepository analyses;
    private final ReviewAspectRepository aspects;
    private final AnalysisService analysisService;
    private final AnalysisWorker worker;
    private final OllamaClient ollama;
    private final AccountRepository accounts;

    public ReviewQueryService(ReviewRepository reviews, ReviewAnalysisRepository analyses,
                              ReviewAspectRepository aspects, AnalysisService analysisService,
                              AnalysisWorker worker, OllamaClient ollama, AccountRepository accounts) {
        this.accounts = accounts;
        this.reviews = reviews;
        this.analyses = analyses;
        this.aspects = aspects;
        this.analysisService = analysisService;
        this.worker = worker;
        this.ollama = ollama;
    }

    public boolean sentimentEnabled(Long accountId) {
        return accounts.findById(accountId).map(a -> a.isSentimentEnabled()).orElse(false);
    }

    /** Sentiment data is only served to customers who opted in. */
    public void requireSentimentEnabled(Long accountId) {
        if (!sentimentEnabled(accountId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Sentiment analysis is not enabled for this account");
        }
    }

    public PageResponse<ReviewDto> search(Long accountId, Integer rating, AiSentiment sentiment, Topic topic,
                                          Pageable pageable) {
        if (!sentimentEnabled(accountId)) {
            if (sentiment != null || topic != null) requireSentimentEnabled(accountId);
            return PageResponse.from(reviews.search(accountId, rating, null, null, null, null, null, pageable)
                    .map(ReviewDto::withoutAnalysis));
        }
        // Topic + POSITIVE/NEGATIVE: match the topic's own sentiment, so the list equals the topic's praise /
        // complaint count (includes minor quibbles inside otherwise neutral reviews).
        if (topic != null && (sentiment == AiSentiment.POSITIVE || sentiment == AiSentiment.NEGATIVE)) {
            return PageResponse.from(reviews.search(accountId, rating, null, null, topic, sentiment, AiSentiment.MIXED,
                    pageable).map(ReviewDto::from));
        }
        // POSITIVE/NEGATIVE include reviews that are also on the other side; MIXED = both; NEUTRAL = neither.
        Boolean wantPos = null, wantNeg = null;
        if (sentiment != null) {
            switch (sentiment) {
                case POSITIVE -> wantPos = true;
                case NEGATIVE -> wantNeg = true;
                case MIXED -> { wantPos = true; wantNeg = true; }
                case NEUTRAL -> { wantPos = false; wantNeg = false; }
            }
        }
        return PageResponse.from(reviews.search(accountId, rating, wantPos, wantNeg, topic, null, null, pageable)
                .map(ReviewDto::from));
    }

    public AnalysisProgress progress(Long accountId) {
        var s = analysisService.status(accountId);
        return new AnalysisProgress(s.total(), s.done(), s.pending(), s.failed(), s.notStarted(),
                worker.queueSize(), ollama.model());
    }

    public ReviewSummary summary(Long accountId) {
        Map<Integer, Long> ratingCounts = new LinkedHashMap<>();
        for (int star = 5; star >= 1; star--) ratingCounts.put(star, 0L);
        long total = 0;
        for (Object[] row : reviews.countByRating(accountId)) {
            long c = (Long) row[1];
            ratingCounts.put((Integer) row[0], c);
            total += c;
        }

        Map<String, Long> ratingSentiment = new LinkedHashMap<>();
        for (Sentiment s : Sentiment.values()) ratingSentiment.put(s.name(), 0L);
        for (Object[] row : reviews.countBySentiment(accountId)) {
            ratingSentiment.put(((Sentiment) row[0]).name(), (Long) row[1]);
        }

        boolean enabled = sentimentEnabled(accountId);
        SentimentBreakdown text = null;
        Double avgScore = null;
        if (enabled) {
            Map<String, Long> modelLabels = new LinkedHashMap<>();
            for (AiSentiment s : AiSentiment.values()) modelLabels.put(s.name(), 0L);
            for (Object[] row : analyses.modelLabelCounts(accountId)) {
                modelLabels.put(((AiSentiment) row[0]).name(), (Long) row[1]);
            }
            Object[] p = analyses.polarityStats(accountId).getFirst();
            text = new SentimentBreakdown(num(p[0]), num(p[1]), num(p[2]), num(p[3]), num(p[4]), modelLabels);
            avgScore = p[5] == null ? null : Math.round(((Number) p[5]).doubleValue() * 100.0) / 100.0;
        }

        Double avg = reviews.averageRating(accountId);
        double rounded = avg == null ? 0.0 : Math.round(avg * 10.0) / 10.0;
        return new ReviewSummary(total, rounded, enabled, ratingCounts, ratingSentiment, text, avgScore,
                enabled ? progress(accountId) : null);
    }

    private static long num(Object o) {
        return o == null ? 0L : ((Number) o).longValue();
    }

    public List<TopicStat> topics(Long accountId) {
        requireSentimentEnabled(accountId);
        Map<Topic, long[]> m = new EnumMap<>(Topic.class); // pos, neu, neg, mixed
        for (Object[] row : aspects.topicStats(accountId)) {
            long[] c = m.computeIfAbsent((Topic) row[0], k -> new long[4]);
            c[((AiSentiment) row[1]).ordinal()] += (Long) row[2];
        }
        return m.entrySet().stream()
                .map(e -> {
                    long[] c = e.getValue();
                    return new TopicStat(e.getKey().name(), e.getKey().label(), c[0], c[1], c[2], c[3],
                            c[0] + c[1] + c[2] + c[3]);
                })
                .sorted(Comparator.comparingLong(TopicStat::total).reversed())
                .toList();
    }

    /** Weekly sentiment buckets by review date (Monday-start weeks), oldest first. */
    public List<TrendPoint> trend(Long accountId, int weeks) {
        requireSentimentEnabled(accountId);
        LocalDate thisWeek = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate from = thisWeek.minusWeeks(weeks - 1L);
        Map<LocalDate, double[]> buckets = new TreeMap<>(); // analysed, pos, neg, both, neutral, scoreSum, scoreCount
        for (int i = 0; i < weeks; i++) buckets.put(from.plusWeeks(i), new double[7]);
        for (Object[] row : analyses.trendRows(accountId, from)) {
            LocalDate week = ((LocalDate) row[0]).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            double[] b = buckets.get(week);
            if (b == null) continue;
            boolean pos = Boolean.TRUE.equals(row[1]);
            boolean neg = Boolean.TRUE.equals(row[2]);
            b[0]++;
            if (pos) b[1]++;
            if (neg) b[2]++;
            if (pos && neg) b[3]++;
            if (!pos && !neg) b[4]++;
            if (row[3] != null) {
                b[5] += (Double) row[3];
                b[6]++;
            }
        }
        return buckets.entrySet().stream().map(e -> {
            double[] b = e.getValue();
            Double avg = b[6] == 0 ? null : Math.round(b[5] / b[6] * 100.0) / 100.0;
            return new TrendPoint(e.getKey(), (long) b[0], (long) b[1], (long) b[2], (long) b[3], (long) b[4], avg);
        }).toList();
    }
}
