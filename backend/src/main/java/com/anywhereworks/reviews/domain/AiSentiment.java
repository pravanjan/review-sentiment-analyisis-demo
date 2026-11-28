package com.anywhereworks.reviews.domain;

/** Sentiment produced by the local LLM from the review text (independent of the star rating). */
public enum AiSentiment {
    POSITIVE, NEUTRAL, NEGATIVE, MIXED
}
