package com.anywhereworks.reviews.analysis;

import com.anywhereworks.reviews.domain.Account;
import com.anywhereworks.reviews.repo.AccountRepository;
import com.anywhereworks.reviews.repo.ReviewAnalysisRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Set;

/**
 * One-off upgrade for accounts created before the opt-in flag existed:
 * accounts that already have analyses keep sentiment enabled, others start disabled.
 * Runs before pending-work recovery so recovery sees the flag.
 */
@Component
public class AccountFlagBackfill {

    private static final Logger log = LoggerFactory.getLogger(AccountFlagBackfill.class);
    private final AccountRepository accounts;
    private final ReviewAnalysisRepository analyses;

    public AccountFlagBackfill(AccountRepository accounts, ReviewAnalysisRepository analyses) {
        this.accounts = accounts;
        this.analyses = analyses;
    }

    @Order(1)
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void backfill() {
        Set<Long> withAnalyses = new HashSet<>(analyses.findAccountIdsWithAnalyses());
        int updated = 0;
        for (Account a : accounts.findAll()) {
            if (a.getSentimentEnabledRaw() == null) {
                a.setSentimentEnabled(withAnalyses.contains(a.getId()));
                updated++;
            }
        }
        if (updated > 0) log.info("Initialised sentiment opt-in flag for {} accounts", updated);
    }
}
