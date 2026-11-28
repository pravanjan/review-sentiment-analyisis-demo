package com.anywhereworks.reviews.repo;

import com.anywhereworks.reviews.domain.AnalysisStatus;
import com.anywhereworks.reviews.domain.ReviewAnalysis;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ReviewAnalysisRepository extends JpaRepository<ReviewAnalysis, Long> {

    @Query("select a from ReviewAnalysis a join fetch a.review r join fetch r.account where a.id = :id")
    Optional<ReviewAnalysis> findForProcessing(@Param("id") Long id);

    @Query("select a.id from ReviewAnalysis a where a.status = :status order by a.requestedAt")
    List<Long> findIdsByStatus(@Param("status") AnalysisStatus status);

    @Query("""
            select a.id from ReviewAnalysis a, Account acc
            where acc.id = a.accountId and acc.sentimentEnabled = true
              and a.status = com.anywhereworks.reviews.domain.AnalysisStatus.PENDING
            order by a.requestedAt""")
    List<Long> findPendingIdsForEnabledAccounts();

    /** Per-review notes for the account summary, newest first: [summary, rating, hasPositive, hasNegative]. */
    @Query("""
            select a.summary, r.rating, a.hasPositive, a.hasNegative from ReviewAnalysis a join a.review r
            where a.accountId = :accountId and a.status = com.anywhereworks.reviews.domain.AnalysisStatus.DONE
            order by r.reviewDate desc, r.id desc""")
    List<Object[]> recentNotes(@Param("accountId") Long accountId, org.springframework.data.domain.Pageable page);

    @Query("select distinct a.accountId from ReviewAnalysis a")
    List<Long> findAccountIdsWithAnalyses();

    @Query("select a.status, count(a) from ReviewAnalysis a where a.accountId = :accountId group by a.status")
    List<Object[]> countByStatus(@Param("accountId") Long accountId);

    @Query("select a.accountId, a.status, count(a) from ReviewAnalysis a group by a.accountId, a.status")
    List<Object[]> countByAccountAndStatus();

    /** Raw model labels (one per review) - kept for transparency. */
    @Query("""
            select a.sentiment, count(a) from ReviewAnalysis a
            where a.accountId = :accountId and a.status = com.anywhereworks.reviews.domain.AnalysisStatus.DONE
            group by a.sentiment""")
    List<Object[]> modelLabelCounts(@Param("accountId") Long accountId);

    /** Multi-label counts: [analysed, positive, negative, both, neutral, avgScore]. */
    @Query("""
            select count(a),
                   coalesce(sum(case when a.hasPositive = true then 1 else 0 end), 0),
                   coalesce(sum(case when a.hasNegative = true then 1 else 0 end), 0),
                   coalesce(sum(case when a.hasPositive = true and a.hasNegative = true then 1 else 0 end), 0),
                   coalesce(sum(case when a.hasPositive = false and a.hasNegative = false then 1 else 0 end), 0),
                   avg(a.score)
            from ReviewAnalysis a
            where a.accountId = :accountId and a.status = com.anywhereworks.reviews.domain.AnalysisStatus.DONE""")
    List<Object[]> polarityStats(@Param("accountId") Long accountId);

    @Query("""
            select a from ReviewAnalysis a
            where a.status = com.anywhereworks.reviews.domain.AnalysisStatus.DONE""")
    List<ReviewAnalysis> findAllDone();

    @Query("""
            select r.reviewDate, a.hasPositive, a.hasNegative, a.score from ReviewAnalysis a join a.review r
            where a.accountId = :accountId and a.status = com.anywhereworks.reviews.domain.AnalysisStatus.DONE
              and r.reviewDate >= :from""")
    List<Object[]> trendRows(@Param("accountId") Long accountId, @Param("from") LocalDate from);
}
