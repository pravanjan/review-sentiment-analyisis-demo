package com.anywhereworks.reviews.analysis;

import com.anywhereworks.reviews.domain.ReviewAnalysis;
import com.anywhereworks.reviews.repo.ReviewAnalysisRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Re-derives polarity for all stored analyses on startup so rule changes apply to existing data
 * without re-running the LLM. Only rows whose flags actually change are written (dirty checking).
 */
@Component
public class PolarityBackfill {

    private static final Logger log = LoggerFactory.getLogger(PolarityBackfill.class);
    private final ReviewAnalysisRepository analyses;

    public PolarityBackfill(ReviewAnalysisRepository analyses) {
        this.analyses = analyses;
    }

    @Order(0)
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void backfill() {
        List<ReviewAnalysis> done = analyses.findAllDone();
        int changed = 0;
        for (ReviewAnalysis a : done) {
            Boolean pos = a.getHasPositive(), neg = a.getHasNegative();
            a.derivePolarity();
            if (!a.getHasPositive().equals(pos) || !a.getHasNegative().equals(neg)) changed++;
        }
        log.info("Polarity check: {} analyses, {} updated", done.size(), changed);
    }
}
