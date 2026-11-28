# ReviewPulse — Review Sentiment Demo

Multi-tenant SaaS demo: each customer account (a business) logs in and sees what its customers say about it.

- **Frontend:** Solid.js + Vite (`frontend/`), UI built with [shadcn-solid](https://shadcn-solid.com) conventions: Tailwind CSS v4, Kobalte primitives, components in `frontend/src/components/ui/`
- **Backend:** Java 21+, Spring Boot 3.5, Spring Data JPA (`backend/`)
- **DB:** H2 (embedded, file-based, open source) — no install needed
- **Sentiment:** local LLM via [Ollama](https://ollama.com) (`llama3.1:8b` by default) — review text never leaves the machine

## Run

```bash
# 0. Local model (once)
ollama pull llama3.1:8b      # Ollama app/daemon must be running on :11434

# 1. Backend  (http://localhost:8080)
cd backend
mvn spring-boot:run

# 2. Frontend (http://localhost:5173) — new terminal
cd frontend
npm install
npm run dev
```

Open http://localhost:5173, expand **Demo accounts**, click a business, sign in.

All demo accounts use password `demo123`:

| Business | Email | Profile |
|---|---|---|
| Bob's Dental House | bob@bobsdental.demo | mostly positive |
| Bright Smile Orthodontics | admin@brightsmile.demo | mixed |
| Sunrise Family Clinic | office@sunriseclinic.demo | mixed |
| Green Leaf Bistro | hello@greenleafbistro.demo | very positive |
| Cozy Corner Bakery | orders@cozycorner.demo | very positive |
| Pawsome Pet Care | care@pawsomepets.demo | positive |
| Urban Fit Gym | team@urbanfit.demo | polarized |
| Sparkle Auto Spa | service@sparkleauto.demo | struggling |
| Summit Law Partners | contact@summitlaw.demo | positive |
| Harbor View Hotel | frontdesk@harborview.demo | mixed |

Seed data (10 businesses, 50–100 reviews each, ~715 total) is generated on first start by
`DataSeeder` with a fixed random seed. To reseed: stop backend, `rm -rf backend/data`, start again.

H2 console: http://localhost:8080/h2-console — JDBC URL `jdbc:h2:file:./data/reviewsdb;AUTO_SERVER=TRUE`, user `sa`, empty password.

## Sentiment analysis (local LLM)

How the AI works (prompts, schemas, guardrails): [`docs/HOW-IT-WORKS.md`](docs/HOW-IT-WORKS.md).
Architecture diagram: [`docs/architecture.html`](docs/architecture.html).

Each review gets a text-based analysis stored in the DB, separate from the star rating:

- `review_analysis`: status (PENDING/DONE/FAILED), sentiment (POSITIVE/NEUTRAL/NEGATIVE/MIXED),
  score (-1..1), confidence, one-line summary, model, duration, attempts, error
- `review_aspect`: topics mentioned (STAFF, WAIT_TIME, PRICE, BILLING, CLEANLINESS, QUALITY,
  COMMUNICATION, FACILITY), each with its own sentiment

The model is called with a JSON schema (`format`) and temperature 0, so output is parseable and repeatable.
Reviews where stars and text disagree (e.g. 5★ with a negative text) are flagged as `mismatch`.

**Multi-label polarity.** A review can be positive *and* negative. Each analysis stores
`hasPositive` / `hasNegative`, derived from the model's overall label **and** its topic sentiments:

- overall POSITIVE / NEGATIVE: that side, plus the other side if any topic is on it
- overall MIXED: both sides
- overall NEUTRAL: both sides only when topics include praise **and** a complaint; a one-sided remark
  ("Decent experience, parking can be tricky") is a minor quibble and stays neutral
- derived category: both → `MIXED` ("both sides"), neither → `NEUTRAL`

So "The hygienist was nice but seemed a bit rushed" (model: NEUTRAL, STAFF+ / WAIT_TIME−) counts in
Positive and Negative. Positive and Negative percentages overlap and can sum to more than 100%.
The model's raw single label is kept as `modelSentiment`. Polarity is re-derived for all stored rows
on startup (`PolarityBackfill`, no LLM calls), so rule changes apply to existing data.

### Per-customer opt-in

Sentiment analysis is a per-account setting (`accounts.sentiment_enabled`, default **off** for new accounts).

- **Off:** dashboard shows star ratings and the review list only. Sentiment endpoints (`/topics`, `/trend`,
  `/analysis/status`, sentiment/topic filters) return `409`, `summary.textSentiment` is `null`, reviews carry
  no `analysis`, and new reviews are **not** sent to the LLM. Admin batch runs skip the account.
- **Turn on** (`POST /api/analysis/enable` or the **Analyse sentiment for all reviews** button): analyses every
  review not analysed yet (first time = all), then each new review is analysed in realtime via pub/sub.
- **Turn off** (`POST /api/analysis/disable` or **Turn off**): sentiment hidden, no further analysis; queued work
  for the account is skipped. Stored results are kept, so turning it back on is instant and only analyses
  reviews added in between.

Accounts that existed before the flag were initialised from their data (already analysed → on).

### Review summary (account level)

A Google-style "review summary" card per account, written by the same local model **from the stored analyses**
(not from raw reviews): star stats, positive/negative/both/neutral counts, per-topic praise/complaint counts, a
deterministic overall balance (e.g. "mostly positive (80% praise, 30% complaint)") and up to 50 recent per-review
AI notes. Output: headline, 2–3 sentence summary, up to 4 likes and 4 dislikes, each tied to a topic.

- **Grounded:** counts shown next to likes/dislikes are review counts per topic from the database, never from the
  model; items with no supporting data are dropped. Clicking one lists exactly those reviews.
- **When:** after the first-time batch finishes; ~10 s after new realtime analyses (debounced, one regeneration per
  burst); on **Refresh**. Stored in `account_insight`; dashboard updates via SSE `insights-updated`.
- Opt-in only (409 when sentiment is off). Config: `app.insights.debounce-seconds`, `app.insights.min-analysed`.

### Public review link

Each business has a public page at `/r/{slug}` (slug = business name + 8 random characters, created on
startup). The owner copies it from **Share review link** on the dashboard. Anyone with the link can read
reviews and write one — no login. While the business has sentiment analysis **on**, the public page also shows
the AI review summary, the sentiment breakdown, per-review labels, and the reviewer sees their own review's
result within seconds. When it is **off**, the public page shows reviews only and new reviews are not analysed.
Abuse basics: validation, a per-visitor rate limit (`app.public.max-reviews-per-window`, `app.public.window-seconds`),
and a hidden honeypot field. No emails, account ids or internal progress are exposed.

### 1. One-time / backfill job

```bash
# Logged-in customer: own account
curl -X POST localhost:8080/api/analysis/run -H "Authorization: Bearer $TOKEN"            # only unanalysed
curl -X POST "localhost:8080/api/analysis/run?mode=ALL" -H "Authorization: Bearer $TOKEN" # re-analyse all

# Admin: one account or ALL customers (X-Admin-Key, default local-admin-key, override with APP_ADMIN_KEY)
curl -X POST "localhost:8080/api/admin/analysis/run" -H "X-Admin-Key: local-admin-key"
curl -X POST "localhost:8080/api/admin/analysis/run?accountId=3&mode=ALL" -H "X-Admin-Key: local-admin-key"
curl localhost:8080/api/admin/analysis/status -H "X-Admin-Key: local-admin-key"         # per-account progress
```

`MISSING` (default) is safe to re-run: it picks up new, pending and failed reviews. The dashboard also
has **Analyse remaining** / **Re-analyse all** buttons.

### 2. Realtime pipeline (pub/sub)

```
POST /api/reviews ─► save review + PENDING analysis ─► publish ReviewCreated (after commit)
                                                          │
                          AnalysisWorker (priority queue, realtime before batch, N workers)
                                                          │  Ollama /api/chat
                          save result ─► publish AnalysisCompleted ─► SseHub ─► /api/events (SSE)
                                                                                   │
                                                          dashboard refreshes summary/topics/trend/list
```

- Pub/sub is in-process (Spring events) for zero setup. The PENDING row is a durable outbox: anything
  unfinished is re-queued on restart. To scale out, publish `Events.*` to Kafka/RabbitMQ/Redis Streams and
  run `AnalysisWorker` as a consumer; nothing else changes.
- Failures retry up to 3 times (5s apart), then become FAILED (re-run with `MISSING`).

Demo it: open the dashboard as Bob, then

```bash
node scripts/simulate-reviews.mjs bob@bobsdental.demo 10 15   # 10 reviews, one every 15s
```

or use **+ Add review** in the UI.

### Throughput

~5–8 s per review with `llama3.1:8b` on an Apple M5; the full 715-review seed takes ~1 hour.
To run requests truly in parallel, set `OLLAMA_NUM_PARALLEL=2` for the Ollama server (matches
`app.analysis.concurrency`). Switch model with `app.ollama.model` (e.g. `gpt-oss`), then run with `mode=ALL`;
the model name is stored per result so you can compare.

## API

All endpoints except login need `Authorization: Bearer <token>`. The account is always taken from
the token (never from the URL), so one tenant cannot read another tenant's reviews.

| Method | Path | Description |
|---|---|---|
| POST | `/api/auth/login` | `{email, password}` → `{token, account}` |
| POST | `/api/auth/logout` | Revoke token |
| GET | `/api/me` | Current account incl. `sentimentEnabled` |
| GET | `/api/reviews/summary` | Rating stats, star-based counts, `textSentiment` {analysed, positive, negative, both, neutral, modelLabels}, avg score, progress |
| GET | `/api/reviews/topics` | Per-topic positive/neutral/negative/mixed counts |
| GET | `/api/reviews/trend?weeks=12` | Weekly analysed / positive / negative / both / neutral and avg score |
| GET | `/api/reviews` | Paged list with analysis. Params: `rating`, `sentiment` (POSITIVE / NEGATIVE include both-sides reviews; MIXED = both; NEUTRAL = neither), `topic`, `sort` (newest/oldest/highest/lowest), `page`, `size` (≤50) |
| POST | `/api/reviews` | Add review `{authorName, rating, title, content, source}`; analysed asynchronously |
| POST | `/api/analysis/enable` | Opt in: analyse all unanalysed reviews, then realtime |
| POST | `/api/analysis/disable` | Opt out: hide sentiment, stop analysing (results kept) |
| POST | `/api/analysis/run?mode=MISSING\|ALL` | One-time analysis for own account (opted in only) |
| GET | `/api/analysis/status` | Progress for own account |
| GET | `/api/reviews/insights` | Account review summary (headline, summary, likes/dislikes with counts, status) |
| POST | `/api/reviews/insights/refresh` | Regenerate the review summary |
| GET | `/api/public/{slug}` | **Public, no login.** Business name, star stats; sentiment + AI summary only while sentiment is on |
| GET | `/api/public/{slug}/reviews` | **Public.** Review list (same sentiment rules; filters `sentiment`, `topic`, `rating`) |
| POST | `/api/public/{slug}/reviews` | **Public.** Write a review `{authorName, rating, title, content}`; 5 per 10 min per visitor; honeypot field `website` |
| GET | `/api/public/{slug}/reviews/{id}` | **Public.** The reviewer polls their own review's analysis |
| GET | `/api/events?token=` | SSE stream: `review-created`, `analysis-completed`, `insights-updated` |
| POST | `/api/admin/analysis/run?accountId=&mode=` | Admin (`X-Admin-Key`): one or all accounts |
| GET | `/api/admin/analysis/status` | Admin: per-account progress, queue size |

## Demo shortcuts (not production-ready)

- Tokens are opaque, kept in memory — restart = everyone logs out. Swap for Spring Security + JWT/OAuth2.
- SSE takes the token as a query param (EventSource can't send headers); tokens can end up in access logs.
- Admin endpoints use a shared key, not real roles.
- `ddl-auto=update` manages the schema; use Flyway/Liquibase migrations for anything real.
- Switch to PostgreSQL: add `org.postgresql:postgresql` dependency and change the `spring.datasource.*` properties.
