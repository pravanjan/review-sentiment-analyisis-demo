package com.anywhereworks.reviews.analysis;

import com.anywhereworks.reviews.domain.Account;
import com.anywhereworks.reviews.repo.AccountRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.Locale;

/** Gives every account a public review-page code like "harbor-view-hotel-k7p2xq" (name + random suffix). */
@Component
public class PublicSlugBackfill {

    private static final Logger log = LoggerFactory.getLogger(PublicSlugBackfill.class);
    private static final char[] ALPHABET = "abcdefghjkmnpqrstuvwxyz23456789".toCharArray();
    private final SecureRandom random = new SecureRandom();
    private final AccountRepository accounts;

    public PublicSlugBackfill(AccountRepository accounts) {
        this.accounts = accounts;
    }

    @Order(2)
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void backfill() {
        int n = 0;
        for (Account a : accounts.findAll()) {
            if (a.getPublicSlug() == null) {
                a.setPublicSlug(newSlug(a.getBusinessName()));
                n++;
            }
        }
        if (n > 0) log.info("Created public review links for {} accounts", n);
    }

    public String newSlug(String businessName) {
        String base = businessName.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
        if (base.length() > 40) base = base.substring(0, 40);
        StringBuilder sb = new StringBuilder(base).append('-');
        for (int i = 0; i < 8; i++) sb.append(ALPHABET[random.nextInt(ALPHABET.length)]);
        return sb.toString();
    }
}
