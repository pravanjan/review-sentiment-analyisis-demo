import { createResource, createSignal, For, onCleanup, onMount, Show } from 'solid-js';
import { LogOut, Share2, Star } from 'lucide-solid';
import { api, UnauthorizedError } from '@/api';
import RatingSummary from '@/components/RatingSummary';
import ReviewList from '@/components/ReviewList';
import AnalysisPanel from '@/components/AnalysisPanel';
import TopicsPanel from '@/components/TopicsPanel';
import TrendChart from '@/components/TrendChart';
import ShareLinkDialog from '@/components/ShareLinkDialog';
import SentimentOptIn from '@/components/SentimentOptIn';
import ReviewSummaryCard from '@/components/ReviewSummaryCard';
import CategoryReviewsDialog from '@/components/CategoryReviewsDialog';
import { SENTIMENTS, TOPICS, sentimentLabel, sentimentVariant } from '@/components/sentiment';
import { Button } from '@/components/ui/button';
import { Badge } from '@/components/ui/badge';
import { NativeSelect } from '@/components/ui/input';
import { Alert, AlertDescription, Skeleton } from '@/components/ui/misc';
import { Toaster, toast } from '@/components/ui/toaster';
import { cn } from '@/lib/utils';

export default function Dashboard(props) {
  const [rating, setRating] = createSignal(null);
  const [sentiment, setSentiment] = createSignal(null);
  const [topic, setTopic] = createSignal(null);
  const [sort, setSort] = createSignal('newest');
  const [page, setPage] = createSignal(0);
  const [showShare, setShowShare] = createSignal(false);
  const [live, setLive] = createSignal(false);
  const [freshIds, setFreshIds] = createSignal(new Set());
  // Popup for one analysed category: { title, description, sentiment?, topic? }
  const [category, setCategory] = createSignal(null);
  const [version, setVersion] = createSignal(0);

  const guard = (p) => p.catch((e) => { if (e instanceof UnauthorizedError) props.onLogout(); throw e; });

  const [summary, { refetch: refetchSummary }] = createResource(() => guard(api.summary()));
  // Fresh account info (e.g. public link code) — the saved session may predate it.
  const [me] = createResource(() => guard(api.me()));
  // Sentiment flag comes from the server on every summary refresh (source of truth).
  const enabled = () => summary.latest?.sentimentEnabled === true;
  // Falsy source => resource does not fetch, so opted-out customers never call sentiment endpoints.
  const [topics, { refetch: refetchTopics }] = createResource(() => enabled() || null, () => guard(api.topics()));
  const [trend, { refetch: refetchTrend }] = createResource(() => enabled() || null, () => guard(api.trend(12)));
  const [insight, { refetch: refetchInsight }] = createResource(() => enabled() || null, () => guard(api.insights()));
  const [reviews, { refetch: refetchReviews }] = createResource(
    () => ({ rating: rating(), sentiment: sentiment(), topic: topic(), sort: sort(), page: page() }),
    (q) => guard(api.reviews(q))
  );

  // Coalesce bursts of events (e.g. a batch job emitting one event per review) into one refresh.
  let refreshTimer;
  const scheduleRefresh = (delay = 300) => {
    if (refreshTimer) return;
    refreshTimer = setTimeout(() => {
      refreshTimer = null;
      refetchSummary(); refetchReviews();
      if (enabled()) { refetchTopics(); refetchTrend(); refetchInsight(); }
      if (category()) setVersion((v) => v + 1);
    }, delay);
  };

  onMount(() => {
    const es = api.events();
    es.addEventListener('connected', () => setLive(true));
    es.onerror = () => setLive(false);
    es.addEventListener('review-created', (e) => {
      const d = JSON.parse(e.data);
      setFreshIds((s) => new Set(s).add(d.reviewId));
      toast({ text: d.analyze ? 'New review received, analysing…' : 'New review received' });
      scheduleRefresh(100);
    });
    es.addEventListener('analysis-completed', (e) => {
      const d = JSON.parse(e.data);
      if (d.realtime) {
        toast(d.status === 'DONE'
          ? { tone: sentimentVariant(d.sentiment), text: `Analysed: ${sentimentLabel(d.sentiment)} — ${d.summary} (${(d.durationMs / 1000).toFixed(1)}s)` }
          : { tone: 'negative', text: 'Analysis failed for a new review' });
        scheduleRefresh(100);
      } else {
        scheduleRefresh(1500); // batch progress: refresh at most every 1.5s
      }
    });
    es.addEventListener('insights-updated', (e) => {
      const d = JSON.parse(e.data);
      if (d.status === 'READY' && !d.updating) toast({ text: 'Review summary updated' });
      refetchInsight();
    });
    onCleanup(() => { es.close(); clearTimeout(refreshTimer); });
  });

  const changeFilter = (setter) => (v) => { setter(v); setPage(0); };

  const onEnabled = (r) => {
    toast({ text: r.queued ? `Sentiment analysis on — analysing ${r.queued} review${r.queued === 1 ? '' : 's'}…` : 'Sentiment analysis on' });
    refetchSummary(); refetchReviews();
  };
  const onDisabled = () => {
    setSentiment(null); setTopic(null); setPage(0);
    toast({ tone: 'neutral', text: 'Sentiment analysis turned off' });
    refetchSummary(); refetchReviews();
  };
  const anyFilter = () => rating() || sentiment() || topic();

  const openHighlight = (item, side) => setCategory({
    title: `${side === 'POSITIVE' ? 'What people like' : 'What people dislike'}: ${item.text}`,
    description: `Reviews that ${side === 'POSITIVE' ? 'praise' : 'criticise'} ${item.label.toLowerCase()}`,
    topic: item.topic, sentiment: side,
  });
  const openSentiment = (m) => setCategory({ title: `${m.label} reviews`, description: m.hint, sentiment: m.key });
  const openTopic = (t) => setCategory({
    title: `Topic: ${t.label}`,
    description: `${t.positive + t.mixed} praise · ${t.negative + t.mixed} complaint · ${t.neutral} neutral mentions`,
    topic: t.topic,
  });
  const showInList = (c) => {
    setRating(null); setTopic(c.topic ?? null); setSentiment(c.sentiment ?? null); setPage(0); setCategory(null);
    setTimeout(() => document.querySelector('.reviews-section')?.scrollIntoView({ behavior: 'smooth' }), 50);
  };

  return (
    <div class="min-h-screen">
      <header class="bg-card/80 sticky top-0 z-40 flex items-center justify-between border-b px-4 py-3 backdrop-blur sm:px-6">
        <div class="text-primary flex items-center gap-2 text-lg font-bold"><Star class="size-5 fill-current" /> ReviewPulse</div>
        <div class="flex items-center gap-4">
          <Badge variant={live() ? 'positive' : 'neutral'} class="live" title={live() ? 'Receiving realtime updates' : 'Reconnecting…'}>
            <span class={cn('size-1.5 rounded-full', live() ? 'bg-positive animate-pulse' : 'bg-neutral')} /> {live() ? 'Live' : 'Offline'}
          </Badge>
          <div class="biz hidden flex-col text-right sm:flex">
            <strong class="text-sm">{props.account.businessName}</strong>
            <span class="text-muted-foreground text-xs">{props.account.email}</span>
          </div>
          <Button variant="outline" size="sm" onClick={props.onLogout}><LogOut /> Log out</Button>
        </div>
      </header>

      <main class="mx-auto grid max-w-6xl grid-cols-[minmax(0,1fr)] gap-5 px-4 pt-6 pb-12">
        <div class="flex items-start justify-between gap-3">
          <div>
            <h1 class="text-2xl font-bold tracking-tight">Customer reviews</h1>
            <p class="text-muted-foreground">What customers are saying about {props.account.businessName}.</p>
          </div>
          <Button onClick={() => setShowShare(true)}><Share2 /> Share review link</Button>
        </div>

        <Show when={enabled() && insight.latest}>
          <ReviewSummaryCard
            insight={insight.latest}
            onRefresh={() => refetchInsight()}
            onSelect={openHighlight}
          />
        </Show>

        <Show when={summary.error}>
          <Alert variant="destructive"><AlertDescription class="text-destructive">Could not load summary: {summary.error.message}</AlertDescription></Alert>
        </Show>
        <Show when={summary.latest} fallback={<Show when={!summary.error}><Skeleton class="h-48 w-full" /></Show>}>
          <RatingSummary
            summary={summary.latest}
            selectedRating={rating()}
            onSelectRating={changeFilter(setRating)}
            onOpenSentiment={openSentiment}
          />
          <Show when={enabled()} fallback={<SentimentOptIn totalReviews={summary.latest.totalReviews} onEnabled={onEnabled} />}>
            <AnalysisPanel progress={summary.latest.analysis} onChange={() => scheduleRefresh(50)} onDisabled={onDisabled} />
          </Show>
        </Show>

        <Show when={enabled()}>
          <section class="insights-grid grid grid-cols-[minmax(0,1fr)] gap-4 md:grid-cols-2">
            <Show when={topics.latest}>
              <TopicsPanel topics={topics.latest} onOpen={openTopic} />
            </Show>
            <Show when={trend.latest}>
              <TrendChart points={trend.latest} />
            </Show>
          </section>
        </Show>

        <section class="reviews-section mt-2">
          <div class="mb-3 flex flex-wrap items-center justify-between gap-3">
            <h2 class="text-xl font-semibold">Reviews</h2>
            <div class="filters flex flex-wrap items-center gap-2">
              <NativeSelect class="w-36" value={rating() ?? ''} onChange={(e) => changeFilter(setRating)(e.currentTarget.value ? Number(e.currentTarget.value) : null)}>
                <option value="">All ratings</option>
                <For each={[5, 4, 3, 2, 1]}>{(n) => <option value={n}>{n} star{n > 1 ? 's' : ''}</option>}</For>
              </NativeSelect>
              <Show when={enabled()}>
                <NativeSelect class="w-48" value={sentiment() ?? ''} onChange={(e) => changeFilter(setSentiment)(e.currentTarget.value || null)}>
                  <option value="">All sentiment</option>
                  <For each={SENTIMENTS}>{(s) => <option value={s.key}>{s.filterLabel}</option>}</For>
                </NativeSelect>
                <NativeSelect class="w-40" value={topic() ?? ''} onChange={(e) => changeFilter(setTopic)(e.currentTarget.value || null)}>
                  <option value="">All topics</option>
                  <For each={TOPICS}>{([k, l]) => <option value={k}>{l}</option>}</For>
                </NativeSelect>
              </Show>
              <NativeSelect class="w-36" value={sort()} onChange={(e) => changeFilter(setSort)(e.currentTarget.value)}>
                <option value="newest">Newest</option>
                <option value="oldest">Oldest</option>
                <option value="highest">Highest rated</option>
                <option value="lowest">Lowest rated</option>
              </NativeSelect>
              <Show when={anyFilter()}>
                <Button variant="link" size="sm" onClick={() => { setRating(null); setSentiment(null); setTopic(null); setPage(0); }}>Clear filters</Button>
              </Show>
            </div>
          </div>
          <Show when={reviews.error}>
            <Alert variant="destructive"><AlertDescription class="text-destructive">Could not load reviews: {reviews.error.message}</AlertDescription></Alert>
          </Show>
          <Show when={reviews.latest} fallback={<div class="grid gap-3"><Skeleton class="h-28" /><Skeleton class="h-28" /></div>}>
            <ReviewList data={reviews.latest} onPage={setPage} freshIds={freshIds()} showSentiment={enabled()} />
          </Show>
        </section>
      </main>

      <CategoryReviewsDialog category={category()} version={version()} onClose={() => setCategory(null)} onShowInList={showInList} />
      <ShareLinkDialog open={showShare()} onOpenChange={setShowShare} slug={me.latest?.publicSlug ?? props.account.publicSlug} sentimentEnabled={enabled()} />
      <Toaster />
    </div>
  );
}
