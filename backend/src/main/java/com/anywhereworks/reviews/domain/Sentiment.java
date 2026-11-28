package com.anywhereworks.reviews.domain;

public enum Sentiment {
    POSITIVE, NEUTRAL, NEGATIVE;

    /** Baseline mapping until a real sentiment model is plugged in. */
    public static Sentiment fromRating(int rating) {
        if (rating >= 4) return POSITIVE;
        if (rating == 3) return NEUTRAL;
        return NEGATIVE;
    }
}
