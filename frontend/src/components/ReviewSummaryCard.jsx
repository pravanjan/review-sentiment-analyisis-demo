import { createSignal, For, Match, Show, Switch } from 'solid-js';
import { Check, RefreshCw, Sparkles, X } from 'lucide-solid';
import { api } from '@/api';
import { Card, CardAction, CardContent, CardDescription, CardFooter, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Badge } from '@/components/ui/badge';
import { Alert, AlertDescription, Separator, Skeleton, Spinner } from '@/components/ui/misc';
import { cn } from '@/lib/utils';

const ago = (iso) => {
  if (!iso) return '';
  const s = Math.max(0, (Date.now() - new Date(iso).getTime()) / 1000);
  if (s < 60) return 'just now';
  if (s < 3600) return `${Math.round(s / 60)} min ago`;
  if (s < 86400) return `${Math.round(s / 3600)} h ago`;
  return `${Math.round(s / 86400)} d ago`;
};

function Highlights(props) {
  const pos = () => props.side === 'POSITIVE';
  return (
    <div class={cn('hl-col', pos() ? 'pos' : 'neg')}>
      <h4 class={cn('mb-1.5 text-sm font-semibold', pos() ? 'text-positive' : 'text-negative')}>{props.title}</h4>
      <Show when={props.items.length} fallback={<p class="text-muted-foreground text-xs">{props.empty}</p>}>
        <ul class="grid gap-0.5">
          <For each={props.items}>
            {(x) => (
              <li>
                <button class="hl-item hover:bg-accent grid w-full cursor-pointer grid-cols-[18px_1fr_auto] items-center gap-2 rounded-md px-1.5 py-1.5 text-left text-sm"
                  onClick={() => props.onSelect?.(x, props.side)}
                  title={`See the ${x.mentions} reviews that ${pos() ? 'praise' : 'criticise'} ${x.label.toLowerCase()}`}>
                  <span class={pos() ? 'text-positive' : 'text-negative'}>{pos() ? <Check class="size-4" /> : <X class="size-4" />}</span>
                  <span>{x.text}</span>
                  <Badge variant="outline" class="hl-count text-muted-foreground font-normal">
                    {x.label} · {x.mentions} {x.mentions === 1 ? 'review' : 'reviews'}
                  </Badge>
                </button>
              </li>
            )}
          </For>
        </ul>
      </Show>
    </div>
  );
}

/** Google-style "review summary": LLM-written from the stored per-review analyses. */
export default function ReviewSummaryCard(props) {
  const [busy, setBusy] = createSignal(false);
  const i = () => props.insight;

  const refresh = async () => {
    setBusy(true);
    try {
      await api.refreshInsights();
      props.onRefresh?.();
    } finally {
      setTimeout(() => setBusy(false), 1500);
    }
  };

  return (
    <Card class="review-summary border-primary/25 from-accent/50 to-card bg-gradient-to-b">
      <CardHeader>
        <CardTitle class="text-primary flex items-center gap-2"><Sparkles class="size-4" /> Review summary <Badge variant="ai">AI</Badge></CardTitle>
        <Show when={i().status === 'READY'}>
          <CardDescription class="rs-meta flex flex-wrap items-center gap-x-1.5 text-xs">
            Based on {i().basedOnAnalysed} analysed reviews · updated {ago(i().generatedAt)}
            <Show when={i().updating}><span class="rs-updating text-primary inline-flex items-center gap-1">· <Spinner /> updating…</span></Show>
            <Show when={!i().updating && i().stale}><span class="rs-updating text-primary">· new reviews, refreshing soon</span></Show>
          </CardDescription>
        </Show>
        <Show when={!props.readOnly && (i().status === 'READY' || i().status === 'FAILED')}>
          <CardAction>
            <Button variant="outline" size="sm" onClick={refresh} disabled={busy() || i().updating || i().pendingNow > 0}>
              <RefreshCw /> Refresh
            </Button>
          </CardAction>
        </Show>
      </CardHeader>

      <CardContent>
        <Switch>
          <Match when={i().status === 'READY'}>
            <p class="rs-headline text-lg leading-snug font-semibold">{i().headline}</p>
            <p class="text-foreground/80 mt-1.5 leading-relaxed">{i().summary}</p>
            <div class="mt-4 grid gap-4 md:grid-cols-2">
              <Highlights title="What people like" items={i().pros} side="POSITIVE" empty="No clear praise yet." onSelect={props.onSelect} />
              <Highlights title="What people dislike" items={i().cons} side="NEGATIVE" empty="No recurring complaints." onSelect={props.onSelect} />
            </div>
          </Match>
          <Match when={i().status === 'WAITING' || i().status === 'GENERATING'}>
            <div class="grid gap-2.5 py-1">
              <Skeleton class="h-5 w-2/3" />
              <Skeleton class="h-3.5 w-full" />
              <Skeleton class="h-3.5 w-5/6" />
            </div>
            <p class="text-muted-foreground mt-3 flex items-center gap-2 text-xs">
              <Spinner />
              {i().status === 'WAITING'
                ? `The summary will be written once analysis finishes (${i().analysedNow} of ${i().analysedNow + i().pendingNow} reviews analysed).`
                : `Writing summary from ${i().analysedNow} analysed reviews…`}
            </p>
          </Match>
          <Match when={i().status === 'FAILED'}>
            <Alert variant="destructive"><AlertDescription class="text-destructive">Could not generate the summary. Try Refresh.</AlertDescription></Alert>
          </Match>
          <Match when={true}>
            <p class="text-muted-foreground text-sm">Not enough analysed reviews for a summary yet.</p>
          </Match>
        </Switch>
      </CardContent>

      <Show when={i().status === 'READY'}>
        <Separator class="mx-5 w-auto" />
        <CardFooter>
          <p class="text-muted-foreground text-xs">
            Written by {i().model} from the sentiment of each review. Counts are reviews per topic, taken from the data. AI summaries can be inaccurate.
          </p>
        </CardFooter>
      </Show>
    </Card>
  );
}
