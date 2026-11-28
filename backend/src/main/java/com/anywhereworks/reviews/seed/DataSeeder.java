package com.anywhereworks.reviews.seed;

import com.anywhereworks.reviews.domain.Account;
import com.anywhereworks.reviews.domain.Review;
import com.anywhereworks.reviews.domain.Sentiment;
import com.anywhereworks.reviews.repo.AccountRepository;
import com.anywhereworks.reviews.repo.ReviewRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Seeds 10 demo businesses with 50-100 reviews each on first start (empty DB).
 * Deterministic (fixed random seed) so every developer sees the same data.
 * All names and emails are fictional demo data.
 */
@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);
    public static final String DEMO_PASSWORD = "demo123";

    private final AccountRepository accounts;
    private final ReviewRepository reviews;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(AccountRepository accounts, ReviewRepository reviews, PasswordEncoder passwordEncoder) {
        this.accounts = accounts;
        this.reviews = reviews;
        this.passwordEncoder = passwordEncoder;
    }

    /** ratingWeights = relative weight of 1..5 stars, so each business has its own personality. */
    record Company(String name, String industry, String email, int[] ratingWeights, String[] staff) {}

    private static final List<Company> COMPANIES = List.of(
            new Company("Bob's Dental House", "dental", "bob@bobsdental.demo",
                    new int[]{5, 6, 12, 30, 47}, new String[]{"Dr. Bob", "Hygienist Maria", "Lisa at the front desk"}),
            new Company("Bright Smile Orthodontics", "dental", "admin@brightsmile.demo",
                    new int[]{12, 14, 18, 28, 28}, new String[]{"Dr. Patel", "Assistant Kevin", "Rachel at reception"}),
            new Company("Sunrise Family Clinic", "clinic", "office@sunriseclinic.demo",
                    new int[]{14, 12, 20, 27, 27}, new String[]{"Dr. Nguyen", "Nurse Tom", "the reception team"}),
            new Company("Green Leaf Bistro", "restaurant", "hello@greenleafbistro.demo",
                    new int[]{4, 6, 10, 30, 50}, new String[]{"Chef Antonio", "our server Jess", "the manager Sam"}),
            new Company("Cozy Corner Bakery", "bakery", "orders@cozycorner.demo",
                    new int[]{3, 4, 10, 28, 55}, new String[]{"Baker Emma", "Josh at the counter", "the owner Helen"}),
            new Company("Pawsome Pet Care", "veterinary", "care@pawsomepets.demo",
                    new int[]{6, 7, 12, 30, 45}, new String[]{"Dr. Rivera", "Vet tech Amy", "the front desk staff"}),
            new Company("Urban Fit Gym", "gym", "team@urbanfit.demo",
                    new int[]{20, 18, 22, 20, 20}, new String[]{"Trainer Mike", "Coach Priya", "the front desk"}),
            new Company("Sparkle Auto Spa", "auto", "service@sparkleauto.demo",
                    new int[]{25, 20, 20, 18, 17}, new String[]{"Manager Carlos", "Dave in detailing", "the cashier"}),
            new Company("Summit Law Partners", "legal", "contact@summitlaw.demo",
                    new int[]{8, 8, 14, 30, 40}, new String[]{"Attorney Grant", "Paralegal Nora", "the intake team"}),
            new Company("Harbor View Hotel", "hotel", "frontdesk@harborview.demo",
                    new int[]{10, 12, 20, 30, 28}, new String[]{"Concierge Pierre", "housekeeping", "the front desk crew"})
    );

    /** industry -> sentiment -> sentences */
    private static final Map<String, Map<Sentiment, String[]>> TEXT = Map.of(
            "dental", Map.of(
                    Sentiment.POSITIVE, new String[]{
                            "The cleaning was thorough and completely painless.",
                            "I used to dread the dentist, but they made me feel totally at ease.",
                            "They explained every step of my root canal and I barely felt a thing.",
                            "My kids actually look forward to their checkups now.",
                            "The office is spotless and the equipment looks very modern.",
                            "My teeth have never looked better after the whitening treatment."},
                    Sentiment.NEUTRAL, new String[]{
                            "The cleaning was fine, nothing special.",
                            "Good dental work but I waited about 25 minutes past my appointment time.",
                            "Treatment was okay, though billing with my insurance was confusing.",
                            "Decent experience overall, parking can be tricky.",
                            "The hygienist was nice but seemed a bit rushed."},
                    Sentiment.NEGATIVE, new String[]{
                            "I waited over an hour and nobody told me why.",
                            "They charged me for a procedure my insurance should have covered and won't fix it.",
                            "My filling fell out two weeks later and they wanted to charge me again.",
                            "The cleaning was rough and my gums bled for days.",
                            "Felt like they were upselling treatments I didn't need."}),
            "clinic", Map.of(
                    Sentiment.POSITIVE, new String[]{
                            "The doctor really listened and didn't rush me.",
                            "Got a same-day appointment when my son was sick, which was a lifesaver.",
                            "Very caring staff and a clean, calm waiting room.",
                            "They followed up by phone the next day to see how I was doing.",
                            "Online booking and test results in the portal are super convenient."},
                    Sentiment.NEUTRAL, new String[]{
                            "The care was okay but the wait was long.",
                            "Doctor was competent, front desk could be friendlier.",
                            "Average clinic experience, nothing to complain about but nothing memorable.",
                            "It took a few days to get my lab results back."},
                    Sentiment.NEGATIVE, new String[]{
                            "Waited two hours in the lobby with a fever.",
                            "The doctor spent maybe three minutes with me and barely looked up.",
                            "They lost my referral paperwork twice.",
                            "Nobody answers the phone; I had to drive in just to book an appointment.",
                            "Got billed for a visit that was supposed to be covered."}),
            "restaurant", Map.of(
                    Sentiment.POSITIVE, new String[]{
                            "The mushroom risotto was incredible, best I've had in years.",
                            "Fresh ingredients, beautiful plating, and generous portions.",
                            "Great vegan options, which are hard to find around here.",
                            "Cozy atmosphere and the patio is lovely in the evening.",
                            "Service was attentive without being intrusive."},
                    Sentiment.NEUTRAL, new String[]{
                            "Food was good but a bit pricey for the portion size.",
                            "Nice place, but it gets very loud on weekends.",
                            "The mains were great, dessert was forgettable.",
                            "We waited 20 minutes for a table even with a reservation."},
                    Sentiment.NEGATIVE, new String[]{
                            "My steak came out cold and overcooked.",
                            "We waited 45 minutes for our food and nobody checked on us.",
                            "Found a hair in my salad and the manager just shrugged.",
                            "Way overpriced for what you get.",
                            "They got our order wrong twice."}),
            "bakery", Map.of(
                    Sentiment.POSITIVE, new String[]{
                            "The croissants are flaky, buttery perfection.",
                            "They made a custom birthday cake that looked and tasted amazing.",
                            "Everything is baked fresh every morning, you can taste it.",
                            "The sourdough is the best in town, I come every Saturday.",
                            "Friendly staff who remember my usual order."},
                    Sentiment.NEUTRAL, new String[]{
                            "Good pastries but they sell out early.",
                            "The coffee is average, the baked goods are better.",
                            "Tasty but on the expensive side.",
                            "Small shop, there's rarely a place to sit."},
                    Sentiment.NEGATIVE, new String[]{
                            "My custom cake order was wrong and they wouldn't refund it.",
                            "The bread I bought was stale by the afternoon.",
                            "Rude service at the counter this morning.",
                            "They were out of almost everything at 10am."}),
            "veterinary", Map.of(
                    Sentiment.POSITIVE, new String[]{
                            "They treated my dog like family.",
                            "Fit us in for an emergency visit and saved my cat's life.",
                            "Clear explanations and no pressure to buy extra services.",
                            "My anxious rescue dog was calm the whole visit thanks to the staff.",
                            "Reasonable prices and they send helpful reminders for vaccines."},
                    Sentiment.NEUTRAL, new String[]{
                            "Good care but the wait room is cramped with dogs and cats together.",
                            "Vet was knowledgeable, prices are a bit high.",
                            "Fine experience, hard to get a weekend appointment."},
                    Sentiment.NEGATIVE, new String[]{
                            "The bill was double the estimate they gave us.",
                            "They misdiagnosed my dog and we had to go elsewhere.",
                            "Waited 90 minutes with a sick puppy.",
                            "Staff seemed rough with my cat."}),
            "gym", Map.of(
                    Sentiment.POSITIVE, new String[]{
                            "Great equipment and it's always clean.",
                            "The trainers actually care about your progress.",
                            "Love the group classes, the energy is amazing.",
                            "Open 24/7, which fits my crazy schedule."},
                    Sentiment.NEUTRAL, new String[]{
                            "Decent gym, but packed after 5pm.",
                            "Good classes, the locker rooms need an update.",
                            "Fine for the price, nothing fancy.",
                            "Some machines are often out of order."},
                    Sentiment.NEGATIVE, new String[]{
                            "Cancelling my membership was a nightmare, they kept charging me.",
                            "Equipment is broken for weeks with no fix.",
                            "Locker rooms are dirty and the showers are cold.",
                            "Hidden fees that were never mentioned when I signed up.",
                            "Way too crowded, waited 20 minutes for a bench."}),
            "auto", Map.of(
                    Sentiment.POSITIVE, new String[]{
                            "My car looks brand new after the full detail.",
                            "Fast, friendly, and they got out stains I thought were permanent.",
                            "Great value for the monthly wash plan.",
                            "They pay attention to the small details like the door jambs."},
                    Sentiment.NEUTRAL, new String[]{
                            "Good wash but took longer than quoted.",
                            "Exterior was great, interior was so-so.",
                            "Okay service, a bit pricey for a basic wash."},
                    Sentiment.NEGATIVE, new String[]{
                            "They scratched my bumper and refused to take responsibility.",
                            "Car still had soap spots and dirt on the wheels.",
                            "Waited two hours for a 45-minute detail.",
                            "Something went missing from my glovebox after the detail.",
                            "Pushy upselling on wax and coatings every single visit."}),
            "legal", Map.of(
                    Sentiment.POSITIVE, new String[]{
                            "They handled my case professionally and won a great settlement.",
                            "Explained everything in plain English, no legal jargon.",
                            "Always returned my calls within a day.",
                            "Made a stressful divorce process much more manageable."},
                    Sentiment.NEUTRAL, new String[]{
                            "Competent work but expensive.",
                            "Good outcome, though communication could be more proactive.",
                            "The process took longer than they initially estimated."},
                    Sentiment.NEGATIVE, new String[]{
                            "I had to chase them for updates for weeks.",
                            "Billed for hours that seemed inflated.",
                            "They missed a filing deadline that hurt my case.",
                            "Felt like just another file number to them."}),
            "hotel", Map.of(
                    Sentiment.POSITIVE, new String[]{
                            "The harbor view from our room was breathtaking.",
                            "Spotless room and the bed was incredibly comfortable.",
                            "Breakfast buffet had a great selection.",
                            "Check-in was quick and they upgraded us for our anniversary."},
                    Sentiment.NEUTRAL, new String[]{
                            "Nice location, but the room was smaller than the photos.",
                            "Good stay overall, Wi-Fi was spotty.",
                            "Clean and comfortable, parking fees are steep.",
                            "Fine hotel, the hallway noise was noticeable at night."},
                    Sentiment.NEGATIVE, new String[]{
                            "Room smelled musty and the AC didn't work.",
                            "Front desk was rude when we reported a problem.",
                            "We were charged twice and it took weeks to get a refund.",
                            "Found stains on the sheets.",
                            "Construction noise started at 7am and nobody warned us."})
    );

    private static final Map<Sentiment, String[]> TITLES = Map.of(
            Sentiment.POSITIVE, new String[]{"Highly recommend!", "Fantastic experience", "Absolutely loved it",
                    "Five stars all the way", "Best in town", "Exceeded expectations", "Will be back"},
            Sentiment.NEUTRAL, new String[]{"It was okay", "Mixed feelings", "Average experience",
                    "Decent but room to improve", "Not bad", "Fine overall"},
            Sentiment.NEGATIVE, new String[]{"Very disappointed", "Would not recommend", "Terrible experience",
                    "Not coming back", "Needs serious improvement", "Frustrating visit"}
    );

    private static final Map<Sentiment, String[]> STAFF_PHRASES = Map.of(
            Sentiment.POSITIVE, new String[]{"%s was wonderful.", "Special thanks to %s!", "%s went above and beyond."},
            Sentiment.NEUTRAL, new String[]{"%s was polite.", "%s did an okay job.", "Dealt mostly with %s, who was fine."},
            Sentiment.NEGATIVE, new String[]{"%s was dismissive.", "%s didn't seem to care.", "I asked for %s and got no help."}
    );

    private static final Map<Sentiment, String[]> CLOSERS = Map.of(
            Sentiment.POSITIVE, new String[]{"Would definitely recommend to friends and family.", "Can't wait to come back.", "Thank you!"},
            Sentiment.NEUTRAL, new String[]{"Might come back.", "Hope they improve a few things.", "Overall, it's fine."},
            Sentiment.NEGATIVE, new String[]{"Save yourself the trouble.", "I'll be taking my business elsewhere.", "Very disappointing."}
    );

    private static final String[] FIRST = {"James", "Olivia", "Liam", "Emma", "Noah", "Ava", "Ethan", "Sophia", "Mason",
            "Isabella", "Lucas", "Mia", "Aiden", "Harper", "Elijah", "Amelia", "Arjun", "Ananya", "Wei", "Mei",
            "Carlos", "Sofia", "Omar", "Fatima", "Daniel", "Chloe", "Ravi", "Priya", "Jack", "Grace"};
    private static final String[] LAST_INITIAL = {"A", "B", "C", "D", "G", "H", "K", "L", "M", "N", "P", "R", "S", "T", "W"};
    private static final String[] SOURCES = {"Google", "Google", "Google", "Yelp", "Facebook", "Website"};

    @Override
    @Transactional
    public void run(String... args) {
        if (accounts.count() > 0) {
            log.info("Seed skipped: {} accounts already exist", accounts.count());
            return;
        }
        Random rnd = new Random(42);
        String hash = passwordEncoder.encode(DEMO_PASSWORD);
        LocalDate today = LocalDate.now();
        int totalReviews = 0;

        for (Company c : COMPANIES) {
            Account account = accounts.save(new Account(c.name(), c.industry(), c.email(), hash));
            int count = 50 + rnd.nextInt(51); // 50..100
            List<Review> batch = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                int rating = pickRating(c.ratingWeights(), rnd);
                Sentiment s = Sentiment.fromRating(rating);
                batch.add(new Review(account,
                        FIRST[rnd.nextInt(FIRST.length)] + " " + LAST_INITIAL[rnd.nextInt(LAST_INITIAL.length)] + ".",
                        rating,
                        pick(TITLES.get(s), rnd),
                        buildContent(c, s, rnd),
                        s,
                        pick(SOURCES, rnd),
                        today.minusDays(rnd.nextInt(365))));
            }
            reviews.saveAll(batch);
            totalReviews += count;
            log.info("Seeded {} with {} reviews", c.name(), count);
        }
        log.info("Seed complete: {} accounts, {} reviews. Demo password: {}", COMPANIES.size(), totalReviews, DEMO_PASSWORD);
    }

    private static String buildContent(Company c, Sentiment s, Random rnd) {
        String[] pool = TEXT.get(c.industry()).get(s);
        StringBuilder sb = new StringBuilder(pick(pool, rnd));
        if (rnd.nextBoolean()) {
            String second = pick(pool, rnd);
            if (!sb.toString().equals(second)) sb.append(' ').append(second);
        }
        if (rnd.nextInt(10) < 4) {
            sb.append(' ').append(String.format(pick(STAFF_PHRASES.get(s), rnd), pick(c.staff(), rnd)));
        }
        if (rnd.nextBoolean()) {
            sb.append(' ').append(pick(CLOSERS.get(s), rnd));
        }
        String text = sb.toString();
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    private static int pickRating(int[] weights, Random rnd) {
        int total = 0;
        for (int w : weights) total += w;
        int r = rnd.nextInt(total);
        for (int i = 0; i < weights.length; i++) {
            r -= weights[i];
            if (r < 0) return i + 1;
        }
        return 5;
    }

    private static String pick(String[] arr, Random rnd) {
        return arr[rnd.nextInt(arr.length)];
    }
}
