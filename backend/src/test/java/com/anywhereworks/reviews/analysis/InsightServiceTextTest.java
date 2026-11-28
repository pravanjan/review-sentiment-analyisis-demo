package com.anywhereworks.reviews.analysis;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class InsightServiceTextTest {

    @Test
    void balanceReflectsProportions() {
        assertThat(InsightService.balance(97, 78, 29)).startsWith("mostly positive (80% of reviews contain praise, 30%");
        assertThat(InsightService.balance(50, 26, 26)).startsWith("mixed");
        assertThat(InsightService.balance(50, 10, 40)).startsWith("mostly negative");
        assertThat(InsightService.balance(86, 67, 24)).startsWith("mostly positive");
        assertThat(InsightService.balance(100, 65, 40)).startsWith("positive with some complaints");
    }

    @Test
    void sentenceCaseOnlyFixesAllCaps() {
        assertThat(InsightService.sentenceCase("LONG WAIT TIMES")).isEqualTo("Long wait times");
        assertThat(InsightService.sentenceCase("Friendly staff at Dr. Bob's")).isEqualTo("Friendly staff at Dr. Bob's");
        assertThat(InsightService.sentenceCase("OK")).isEqualTo("OK");
    }
}
