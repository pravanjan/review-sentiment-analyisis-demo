package com.anywhereworks.reviews.repo;

import com.anywhereworks.reviews.domain.AccountInsight;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface AccountInsightRepository extends JpaRepository<AccountInsight, Long> {
    List<AccountInsight> findByStaleSinceBefore(Instant cutoff);
}
