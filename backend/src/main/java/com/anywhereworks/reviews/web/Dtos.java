package com.anywhereworks.reviews.web;

import com.anywhereworks.reviews.domain.Account;
import com.anywhereworks.reviews.domain.AiSentiment;
import com.anywhereworks.reviews.domain.AnalysisStatus;
import com.anywhereworks.reviews.domain.Review;
import com.anywhereworks.reviews.domain.ReviewAnalysis;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class Dtos {
    private Dtos() {}

    public record LoginRequest(@NotBlank String email, @NotBlank String password) {}

    public record LoginResponse(String token, AccountDto account) {}

    public record AccountDto(Long id, String businessName, String industry, String email,
                             boolean sentimentEnabled, Instant sentimentEnabledAt, String publicSlug) {
        public static AccountDto from(Account a) {
            return new AccountDto(a.getId(), a.getBusinessName(), a.getIndustry(), a.getLoginEmail(),
                    a.isSentimentEnabled(), a.getSentimentEnabledAt(), a.getPublicSlug());
        }
    }

    public record CreateReviewRequest(@NotBlank @Size(max = 100) String authorName,
                                      @Min(1) @Max(5) int rating,
                                      @NotBlank @Size(max = 200) String title,
                                      @NotBlank @Size(max = 2000) String content,
                                      @Size(max = 50) String source) {}

    public record AspectDto(String topic, String label, String sentiment) {}

    /**
     * sentiment = derived polarity (MIXED when the review has both praise and a complaint);
     * modelSentiment = the model's single overall label, kept for transparency.
     */
    public record AnalysisDto(String status, String sentiment, String modelSentiment,
                              Boolean hasPositive, Boolean hasNegative, Double score, Double confidence,
                              String summary, List<AspectDto> aspects, String model, Long durationMs,
                              Instant analyzedAt) {
        public static AnalysisDto pending() {
            return new AnalysisDto("PENDING", null, null, null, null, null, null, null, List.of(), null, null, null);
        }

        public static AnalysisDto from(ReviewAnalysis a) {
            if (a == null) return null;
            boolean done = a.getStatus() == AnalysisStatus.DONE;
            List<AspectDto> aspects = done
                    ? a.getAspects().stream()
                        .map(x -> new AspectDto(x.getTopic().name(), x.getTopic().label(), x.getSentiment().name()))
                        .toList()
                    : List.of();
            AiSentiment polarity = a.getPolarity();
            return new AnalysisDto(a.getStatus().name(), polarity == null ? null : polarity.name(),
                    a.getSentiment() == null ? null : a.getSentiment().name(),
                    a.getHasPositive(), a.getHasNegative(), a.getScore(), a.getConfidence(), a.getSummary(),
                    aspects, a.getModel(), a.getDurationMs(), a.getAnalyzedAt());
        }
    }

    /**
     * ratingSentiment = derived from stars; analysis = derived from text by the local LLM.
     * mismatch = stars and text clearly disagree (worth a human look).
     */
    public record ReviewDto(Long id, String authorName, int rating, String title, String content,
                            String ratingSentiment, String source, LocalDate reviewDate,
                            AnalysisDto analysis, boolean mismatch) {
        /** Without sentiment: analysis omitted (customer opted out). */
        public static ReviewDto withoutAnalysis(Review r) {
            return new ReviewDto(r.getId(), r.getAuthorName(), r.getRating(), r.getTitle(), r.getContent(),
                    r.getSentiment().name(), r.getSource(), r.getReviewDate(), null, false);
        }

        public static ReviewDto from(Review r) {
            ReviewAnalysis a = r.getAnalysis();
            AiSentiment polarity = a == null ? null : a.getPolarity();
            boolean mismatch = (r.getRating() >= 4 && polarity == AiSentiment.NEGATIVE) ||
                    (r.getRating() <= 2 && polarity == AiSentiment.POSITIVE);
            return new ReviewDto(r.getId(), r.getAuthorName(), r.getRating(), r.getTitle(), r.getContent(),
                    r.getSentiment().name(), r.getSource(), r.getReviewDate(), AnalysisDto.from(a), mismatch);
        }
    }

    public record AnalysisProgress(long total, long done, long pending, long failed, long notStarted,
                                   int queueSize, String model) {}

    /**
     * Multi-label text sentiment. positive and negative overlap: a review with praise AND a complaint
     * is counted in both (and in "both"). Percentages are of "analysed" and may sum to more than 100.
     */
    public record SentimentBreakdown(long analysed, long positive, long negative, long both, long neutral,
                                     Map<String, Long> modelLabels) {}

    /**
     * ratingSentimentCounts: from stars. textSentiment / averageSentimentScore / analysis are null when the
     * customer has not opted in to sentiment analysis.
     */
    public record ReviewSummary(long totalReviews, double averageRating, boolean sentimentEnabled,
                                Map<Integer, Long> ratingCounts,
                                Map<String, Long> ratingSentimentCounts,
                                SentimentBreakdown textSentiment,
                                Double averageSentimentScore,
                                AnalysisProgress analysis) {}

    public record TopicStat(String topic, String label, long positive, long neutral, long negative, long mixed,
                            long total) {}

    /** positive / negative overlap by "both" (multi-label). */
    public record TrendPoint(LocalDate weekStart, long analysed, long positive, long negative, long both,
                             long neutral, Double averageScore) {}

    public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {
        public static <T> PageResponse<T> from(Page<T> p) {
            return new PageResponse<>(p.getContent(), p.getNumber(), p.getSize(), p.getTotalElements(), p.getTotalPages());
        }
    }
}
