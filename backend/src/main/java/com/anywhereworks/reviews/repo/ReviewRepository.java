package com.anywhereworks.reviews.repo;

import com.anywhereworks.reviews.domain.Review;
import com.anywhereworks.reviews.domain.Topic;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    /**
     * Tenant-scoped search; null params mean "no filter".
     * wantPos/wantNeg filter on multi-label polarity, so "positive" includes reviews that are also negative.
     * aspectS1/aspectS2: with a topic, match that topic's own sentiment ("reviews criticising wait time").
     */
    @Query(value = """
            select r from Review r left join fetch r.analysis a
            where r.account.id = :accountId
              and (:rating is null or r.rating = :rating)
              and (:wantPos is null or a.hasPositive = :wantPos)
              and (:wantNeg is null or a.hasNegative = :wantNeg)
              and (:topic is null or exists (select 1 from ReviewAspect x where x.analysis = a and x.topic = :topic
                and (:aspectS1 is null or x.sentiment = :aspectS1 or x.sentiment = :aspectS2)))""",
            countQuery = """
            select count(r) from Review r left join r.analysis a
            where r.account.id = :accountId
              and (:rating is null or r.rating = :rating)
              and (:wantPos is null or a.hasPositive = :wantPos)
              and (:wantNeg is null or a.hasNegative = :wantNeg)
              and (:topic is null or exists (select 1 from ReviewAspect x where x.analysis = a and x.topic = :topic
                and (:aspectS1 is null or x.sentiment = :aspectS1 or x.sentiment = :aspectS2)))""")
    Page<Review> search(@Param("accountId") Long accountId,
                        @Param("rating") Integer rating,
                        @Param("wantPos") Boolean wantPos,
                        @Param("wantNeg") Boolean wantNeg,
                        @Param("topic") Topic topic,
                        @Param("aspectS1") com.anywhereworks.reviews.domain.AiSentiment aspectS1,
                        @Param("aspectS2") com.anywhereworks.reviews.domain.AiSentiment aspectS2,
                        Pageable pageable);

    @Query("select avg(r.rating) from Review r where r.account.id = :accountId")
    Double averageRating(@Param("accountId") Long accountId);

    @Query("select r.rating, count(r) from Review r where r.account.id = :accountId group by r.rating")
    List<Object[]> countByRating(@Param("accountId") Long accountId);

    @Query("select r.sentiment, count(r) from Review r where r.account.id = :accountId group by r.sentiment")
    List<Object[]> countBySentiment(@Param("accountId") Long accountId);

    @Query("select count(r) from Review r where r.account.id = :accountId")
    long countByAccount(@Param("accountId") Long accountId);

    /** Reviews with no successful analysis yet (missing row, PENDING or FAILED). accountId null = all opted-in accounts. */
    @Query("""
            select r.id from Review r
            where (:accountId is null or r.account.id = :accountId)
              and r.account.sentimentEnabled = true
              and not exists (select 1 from ReviewAnalysis a where a.review = r
                              and a.status = com.anywhereworks.reviews.domain.AnalysisStatus.DONE)
            order by r.id""")
    List<Long> findIdsNotAnalyzed(@Param("accountId") Long accountId);

    @Query("""
            select r.id from Review r
            where (:accountId is null or r.account.id = :accountId) and r.account.sentimentEnabled = true
            order by r.id""")
    List<Long> findAllIds(@Param("accountId") Long accountId);
}
