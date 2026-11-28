package com.anywhereworks.reviews.domain;

import org.junit.jupiter.api.Test;

import java.util.List;

import static com.anywhereworks.reviews.domain.AiSentiment.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ReviewAnalysisPolarityTest {

    private static ReviewAnalysis analysed(AiSentiment overall, ReviewAspect... aspects) {
        ReviewAnalysis a = new ReviewAnalysis();
        a.complete(overall, 0, 0.9, "s", "test-model", 1, List.of(aspects));
        return a;
    }

    private static ReviewAspect aspect(Topic t, AiSentiment s) {
        return new ReviewAspect(t, s);
    }

    @Test
    void neutralOverallWithPraiseAndComplaintCountsOnBothSides() {
        var a = analysed(NEUTRAL, aspect(Topic.STAFF, POSITIVE), aspect(Topic.WAIT_TIME, NEGATIVE));
        assertEquals(true, a.getHasPositive());
        assertEquals(true, a.getHasNegative());
        assertEquals(MIXED, a.getPolarity());
    }

    @Test
    void positiveOverallWithOneComplaintIsBothSides() {
        var a = analysed(POSITIVE, aspect(Topic.QUALITY, POSITIVE), aspect(Topic.FACILITY, NEGATIVE));
        assertEquals(MIXED, a.getPolarity());
    }

    @Test
    void mixedOverallWithoutAspectsIsBothSides() {
        assertEquals(MIXED, analysed(MIXED).getPolarity());
    }

    @Test
    void neutralTopicsDoNotAddASide() {
        var a = analysed(POSITIVE, aspect(Topic.QUALITY, POSITIVE), aspect(Topic.FACILITY, NEUTRAL));
        assertEquals(POSITIVE, a.getPolarity());
        assertEquals(false, a.getHasNegative());
    }

    @Test
    void neutralWithNoPolarTopicsStaysNeutral() {
        var a = analysed(NEUTRAL, aspect(Topic.FACILITY, NEUTRAL));
        assertEquals(NEUTRAL, a.getPolarity());
    }

    @Test
    void neutralWithOnlyAComplaintTopicIsAMinorQuibble() {
        var a = analysed(NEUTRAL, aspect(Topic.FACILITY, NEGATIVE), aspect(Topic.CLEANLINESS, NEUTRAL));
        assertEquals(NEUTRAL, a.getPolarity());
        assertEquals(false, a.getHasNegative());
    }

    @Test
    void neutralWithOnlyPraiseTopicStaysNeutral() {
        assertEquals(NEUTRAL, analysed(NEUTRAL, aspect(Topic.STAFF, POSITIVE)).getPolarity());
    }

    @Test
    void negativeOverallWithPraiseIsBothSides() {
        assertEquals(MIXED, analysed(NEGATIVE, aspect(Topic.STAFF, POSITIVE), aspect(Topic.BILLING, NEGATIVE)).getPolarity());
    }

    @Test
    void negativeOnlyStaysNegative() {
        assertEquals(NEGATIVE, analysed(NEGATIVE, aspect(Topic.BILLING, NEGATIVE)).getPolarity());
    }
}
