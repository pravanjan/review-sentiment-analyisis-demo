import { For, Show } from 'solid-js';
import Stars from './Stars';
import { SENTIMENTS } from './sentiment';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Badge } from '@/components/ui/badge';
import { cn } from '@/lib/utils';

const STAR_BAR = { 5: 'bg-positive', 4: 'bg-positive', 3: 'bg-star', 2: 'bg-negative', 1: 'bg-negative' };

export default function RatingSummary(props) {
  const s = () => props.summary;
  const t = () => s().textSentiment;
  const pct = (n, of = s().totalReviews) => (of ? Math.round((n / of) * 100) : 0);
  const ratingPositive = () => pct(s().ratingSentimentCounts.POSITIVE ?? 0);

  const rowClass = (active, interactive = true) => cn('grid w-full items-center gap-3 rounded-md px-2 py-1.5 text-left text-sm',
    interactive ? 'hover:bg-accent cursor-pointer' : 'cursor-default', active && 'bg-accent');

  return (
    <section class={cn('summary-grid grid grid-cols-[minmax(0,1fr)] gap-4 md:grid-cols-[220px_minmax(0,1fr)]', s().sentimentEnabled && 'lg:grid-cols-[220px_minmax(0,1fr)_minmax(0,1fr)]')}>
      <Card class="items-center justify-center gap-2 text-center">
        <div class="overall-score text-6xl font-bold tracking-tight">{s().averageRating.toFixed(1)}</div>
        <Stars value={s().averageRating} size={26} />
        <div class="text-muted-foreground text-sm">Based on {s().totalReviews} reviews</div>
        <Show when={s().averageSentimentScore != null}>
          <Badge variant="secondary" class="score-pill mt-1" title="Average LLM sentiment score (-1 to 1)">
            Sentiment score <strong>{s().averageSentimentScore > 0 ? '+' : ''}{s().averageSentimentScore.toFixed(2)}</strong>
          </Badge>
        </Show>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>Rating breakdown</CardTitle>
          <CardDescription>{props.onSelectRating ? 'Click a row to filter reviews' : 'Share of reviews per star rating'}</CardDescription>
        </CardHeader>
        <CardContent class="grid gap-0.5">
          <For each={[5, 4, 3, 2, 1]}>
            {(star) => {
              const count = () => s().ratingCounts[star] ?? 0;
              return (
                <button class={cn('bar-row grid-cols-[36px_1fr_32px_40px]', rowClass(props.selectedRating === star, !!props.onSelectRating))}
                  disabled={!props.onSelectRating} onClick={() => props.onSelectRating?.(props.selectedRating === star ? null : star)}>
                  <span class="whitespace-nowrap">{star} ★</span>
                  <span class="bg-muted h-2 overflow-hidden rounded-full">
                    <span class={cn('block h-full rounded-full transition-[width] duration-500', STAR_BAR[star])} style={{ width: `${pct(count())}%` }} />
                  </span>
                  <span class="text-right font-semibold">{count()}</span>
                  <span class="text-muted-foreground text-xs">{pct(count())}%</span>
                </button>
              );
            }}
          </For>
        </CardContent>
      </Card>

      <Show when={s().sentimentEnabled}>
        <Card>
          <CardHeader>
            <CardTitle class="flex items-center gap-2">Text sentiment <Badge variant="ai">AI</Badge></CardTitle>
            <CardDescription>From review text by {s().analysis?.model ?? s().model} · {t().analysed} of {s().totalReviews} analysed · click to view</CardDescription>
          </CardHeader>
          <CardContent class="grid gap-0.5">
            <Show when={t().analysed > 0} fallback={<p class="text-muted-foreground text-sm">No reviews analysed yet.</p>}>
              <For each={SENTIMENTS}>
                {(m) => (
                  <button class={cn('polarity-row grid-cols-[10px_84px_1fr_40px_36px]', rowClass(false))}
                    title={`${m.hint} — click to see them`} onClick={() => props.onOpenSentiment(m)}>
                    <span class={cn('size-2.5 rounded-full', m.bar)} />
                    <span>{m.label}</span>
                    <span class="bg-muted h-2 overflow-hidden rounded-full">
                      <span class={cn('block h-full rounded-full transition-[width] duration-500', m.bar)} style={{ width: `${pct(t()[m.field], t().analysed)}%` }} />
                    </span>
                    <strong class="text-right">{pct(t()[m.field], t().analysed)}%</strong>
                    <span class="text-muted-foreground text-xs">({t()[m.field]})</span>
                  </button>
                )}
              </For>
              <p class="overlap-note text-muted-foreground mt-2 text-xs">
                {t().both} review{t().both === 1 ? '' : 's'} mention both praise and a complaint and count in Positive <em>and</em> Negative.
              </p>
            </Show>
            <p class="text-muted-foreground mt-2 border-t border-dashed pt-2 text-xs">Star-based: {ratingPositive()}% positive (4–5★)</p>
          </CardContent>
        </Card>
      </Show>
    </section>
  );
}
