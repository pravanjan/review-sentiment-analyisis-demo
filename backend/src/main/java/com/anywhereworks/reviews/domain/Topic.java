package com.anywhereworks.reviews.domain;

/** Fixed aspect taxonomy so topic stats are consistent and queryable across all accounts. */
public enum Topic {
    STAFF("Staff", "people: friendliness, professionalism, attitude, skill of named staff"),
    WAIT_TIME("Wait time", "waiting, delays, punctuality, speed of service"),
    PRICE("Price & value", "cost, value for money, expensive/cheap, upselling"),
    BILLING("Billing", "invoices, insurance, charges, double billing, refunds, fees"),
    CLEANLINESS("Cleanliness", "clean or dirty premises, rooms, equipment, hygiene"),
    QUALITY("Service quality", "quality of the core product, treatment, food, work or result"),
    COMMUNICATION("Communication", "explanations, responsiveness, phone/email, follow-up"),
    FACILITY("Facility", "location, parking, ambiance, noise, comfort, equipment condition");

    private final String label;
    private final String description;

    Topic(String label, String description) {
        this.label = label;
        this.description = description;
    }

    public String label() { return label; }
    public String description() { return description; }
}
