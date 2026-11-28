package com.anywhereworks.reviews.repo;

import com.anywhereworks.reviews.domain.ReviewAspect;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ReviewAspectRepository extends JpaRepository<ReviewAspect, Long> {

    @Query("select x.topic, x.sentiment, count(x) from ReviewAspect x where x.accountId = :accountId group by x.topic, x.sentiment")
    List<Object[]> topicStats(@Param("accountId") Long accountId);
}
